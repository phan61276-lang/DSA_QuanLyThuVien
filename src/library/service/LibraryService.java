package library.service;

import library.ds.MinHeapQueue;
import library.model.Book;
import library.model.BookStatus;
import library.model.LoanRecord;
import library.model.Member;
import library.model.WaitRequest;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;

public class LibraryService {
    public static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    public static final int DEFAULT_LOAN_DAYS = 120;
    public static final int MAX_LOANS_PER_MEMBER = 5;

    public enum LoanFilter { ALL, ACTIVE, OVERDUE }

    private final LibraryIndex index;
    private final HashMap<String, LoanRecord> activeLoans = new HashMap<>();
    private final List<LoanRecord> allLoanRecords = new ArrayList<>();
    private long waitSeqCounter = 0;
    private long loanSeqCounter = 0;

    public LibraryService(LibraryIndex index) {
        this.index = index;
    }

    public static long todayEpochDay() {
        return LocalDate.now(VN_ZONE).toEpochDay();
    }

    public boolean addNewBook(Book book) {
        return index.addBookIndex(book);
    }

    public boolean addStock(String bookId, int delta) {
        if (delta < 1) throw new IllegalArgumentException("So luong cong them phai > 0");
        Book b = index.findBookByIdAvl(bookId);
        if (b == null) return false;
        b.addCopies(delta);
        return true;
    }

    /**
     * Dung cho nhap CSV.
     * @return true neu them dau sach moi, false neu da ton tai va cong don so luong
     */
    public boolean addOrMergeFromImport(Book imported) {
        Book existing = index.findBookById(imported.getBookId());
        if (existing == null) {
            index.addBookIndex(imported);
            return true;
        }
        existing.addCopies(imported.getTotalCopies());
        return false;
    }

    /** Nap lai phieu muon/tra tu file loans.csv luc khoi dong. */
    public boolean restoreLoanFromStorage(LoanRecord rec, String memberName) {
        if (activeLoans.containsKey(rec.getRecordId())) return false;
        for (LoanRecord existing : allLoanRecords) {
            if (existing.getRecordId().equals(rec.getRecordId())) return false;
        }

        String mssv = rec.getMemberId();
        Member m = index.findMemberById(mssv);
        if (m == null) {
            String cleanName = (memberName == null || memberName.isBlank()) ? ("SV " + mssv) : memberName.trim();
            m = new Member(mssv, cleanName, 3);
            index.registerMember(m);
        }

        allLoanRecords.add(rec);
        index.addLoanToMember(mssv, rec);

        if (!rec.isReturned()) {
            activeLoans.put(rec.getRecordId(), rec);
            m.incLoans();
        }

        long seq = parsePmNumber(rec.getRecordId());
        if (seq > loanSeqCounter) loanSeqCounter = seq;
        return true;
    }

    /** Dong bo lai so ban con cua tung dau sach co phieu dang muon sau khi nap loans.csv (tranh tru 2 lan). */
    public void syncAvailableCopiesFromActiveLoans() {
        HashMap<String, Integer> activeCountByBook = new HashMap<>();
        for (LoanRecord rec : activeLoans.values()) {
            if (!rec.isReturned()) {
                activeCountByBook.merge(rec.getBookId(), 1, Integer::sum);
            }
        }
        for (var entry : activeCountByBook.entrySet()) {
            Book b = index.findBookByIdAvl(entry.getKey());
            if (b != null) {
                b.setAvailableCopiesForSync(b.getTotalCopies() - entry.getValue());
            }
        }
    }

    private long parsePmNumber(String recordId) {
        if (recordId == null) return 0;
        String upper = recordId.trim().toUpperCase();
        if (!upper.startsWith("PM-")) return 0;
        try {
            return Long.parseLong(upper.substring(3));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    public boolean updateBook(String bookId, String newTitle, String newAuthor, int newPublishYear) {
        Book b = index.findBookByIdAvl(bookId);
        if (b == null) return false;

        String oldTitleKey = LibraryIndex.titleKey(b);
        b.setTitle(newTitle);
        b.setAuthor(newAuthor);
        b.setPublishYear(newPublishYear);
        index.updateTitleIndex(b, oldTitleKey);
        return true;
    }

    public boolean hasActiveLoansForBook(String bookId) {
        String id = LibraryIndex.normalizeId(bookId);
        for (LoanRecord rec : activeLoans.values()) {
            if (!rec.isReturned() && rec.getBookId().equals(id)) return true;
        }
        return false;
    }

    public boolean deleteBook(String bookId) {
        Book b = index.findBookByIdAvl(bookId);
        if (b == null) return false;
        if (b.getAvailableCopies() < b.getTotalCopies() || hasActiveLoansForBook(b.getBookId())) {
            throw new IllegalStateException("Khong the xoa: sach dang co nguoi muon.");
        }
        return index.removeBookIndex(b.getBookId()) != null;
    }

    public Book findBookById(String bookId) {
        return index.findBookById(bookId);
    }

    public Book findBookByIdAvl(String bookId) {
        return index.findBookByIdAvl(bookId);
    }

    public List<Book> searchByTitlePrefix(String prefix) {
        return index.findBooksByTitlePrefix(prefix);
    }

    public Member findMember(String mssv) {
        return index.findMemberById(mssv);
    }

    public boolean registerIfAbsent(String mssv, String fullName, int priorityLevel) {
        String id = LibraryIndex.normalizeId(mssv);
        if (id.isEmpty()) throw new IllegalArgumentException("MSSV khong duoc de trong");
        if (index.findMemberById(id) != null) return false;
        if (fullName == null || fullName.isBlank()) throw new IllegalArgumentException("Ho ten khong duoc de trong");
        return index.registerMember(new Member(id, fullName.trim(), priorityLevel));
    }

    public String enqueueWaitForBook(String memberId, String bookId) {
        Member m = index.findMemberById(memberId);
        Book b = index.findBookByIdAvl(bookId);
        if (m == null || b == null) return "LOI: Khong tim thay doc gia hoac sach.";
        WaitRequest req = new WaitRequest(m.getMemberId(), m.getPriorityLevel(), ++waitSeqCounter);
        index.enqueueWait(b.getBookId(), req);
        return "Da dua " + m.getMemberId() + " vao hang doi uu tien (muc " + m.getPriorityLevel() + ").";
    }

    public String borrowBook(String memberId, String bookId, long today, int loanDays) {
        Member m = index.findMemberById(memberId);
        Book b = index.findBookByIdAvl(bookId);
        if (m == null || b == null) return "LOI: Khong tim thay doc gia hoac sach.";
        if (!m.canBorrow(MAX_LOANS_PER_MEMBER)) {
            return "LOI: Sinh vien da muon toi da " + MAX_LOANS_PER_MEMBER + " cuon dang giu.";
        }

        if (!b.borrowOne()) {
            return "LOI: Sach [" + b.getBookId() + "] da het ban co san.";
        }

        String recId = "PM-" + (++loanSeqCounter);
        LoanRecord rec = new LoanRecord(recId, b.getBookId(), m.getMemberId(), today, today + loanDays);
        activeLoans.put(recId, rec);
        allLoanRecords.add(rec);
        index.addLoanToMember(m.getMemberId(), rec);
        m.incLoans();

        return String.format(
                "THANH CONG! Ma phieu: %s | Sach: [%s] %s | Ngay muon: %s | Han tra: %s",
                recId,
                b.getBookId(),
                b.getTitle(),
                LoanRecord.formatDate(rec.getBorrowEpochDay()),
                LoanRecord.formatDate(rec.getDueEpochDay())
        );
    }

    public String returnBook(String memberId, String loanRecordId, long today) {
        String mssv = LibraryIndex.normalizeId(memberId);
        String recId = LibraryIndex.normalizeId(loanRecordId);
        if (mssv.isEmpty()) return "LOI: MSSV khong hop le.";
        if (recId.isEmpty()) return "LOI: Ma phieu khong hop le.";

        Member m = index.findMemberById(mssv);
        if (m == null) return "LOI: Khong tim thay sinh vien co MSSV: " + mssv;

        LoanRecord rec = activeLoans.get(recId);
        if (rec == null) {
            for (LoanRecord old : index.getLoansOfMember(mssv)) {
                if (old.getRecordId().equals(recId) && old.isReturned()) {
                    return "LOI: Phieu " + recId + " da duoc tra truoc do.";
                }
            }
            return "LOI: Khong tim thay phieu dang muon co ma: " + recId;
        }

        if (!rec.getMemberId().equals(mssv)) {
            return "LOI: Phieu " + recId + " khong thuoc ve MSSV " + mssv + ".";
        }

        activeLoans.remove(recId);
        Book b = index.findBookByIdAvl(rec.getBookId());

        rec.markReturned(today);
        m.decLoans();
        if (b != null) b.returnOne();

        WaitRequest next = index.pollWait(rec.getBookId());
        if (next != null && b != null) {
            b.setStatus(BookStatus.RESERVED);
        }

        String base = "DA TRA phieu " + recId + " | Ngay tra: " + LoanRecord.formatDate(today);
        if (next != null) {
            base += " | Giu cho uu tien cho MSSV: " + next.memberId();
        }
        return base;
    }

    public List<Book> topBorrowedBooks(int k) {
        if (k <= 0) return List.of();
        MinHeapQueue<Book> minHeap = new MinHeapQueue<>(
                Comparator.comparingInt(Book::getBorrowCount)
                        .thenComparing((a, b) -> LibraryIndex.compareBookIds(b.getBookId(), a.getBookId()))
        );
        for (Book b : index.getBooksById().values()) {
            minHeap.offer(b);
            if (minHeap.size() > k) minHeap.poll();
        }
        List<Book> res = new ArrayList<>();
        while (!minHeap.isEmpty()) res.add(minHeap.poll());
        res.sort(Comparator.comparingInt(Book::getBorrowCount).reversed()
                .thenComparing(Book::getBookId, LibraryIndex::compareBookIds));
        return res;
    }

    public List<LoanRecord> getLoansOfMember(String memberId) {
        return index.getLoansOfMember(memberId);
    }

    public List<LoanRecord> getActiveLoansOfMember(String memberId) {
        List<LoanRecord> res = new ArrayList<>();
        for (LoanRecord r : index.getLoansOfMember(memberId)) {
            if (!r.isReturned()) res.add(r);
        }
        return res;
    }

    public List<LoanRecord> getAllLoanRecords() {
        return List.copyOf(allLoanRecords);
    }

    public List<LoanRecord> getLoansByFilter(LoanFilter filter, long today) {
        List<LoanRecord> res = new ArrayList<>();
        for (LoanRecord r : allLoanRecords) {
            switch (filter) {
                case ALL -> res.add(r);
                case ACTIVE -> {
                    if (!r.isReturned()) res.add(r);
                }
                case OVERDUE -> {
                    if (r.isOverdue(today)) res.add(r);
                }
            }
        }
        return res;
    }

    public LibraryIndex getIndex() { return index; }
}
