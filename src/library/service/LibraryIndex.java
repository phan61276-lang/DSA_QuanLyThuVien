package library.service;

import library.ds.AvlTree;
import library.ds.MinHeapQueue;
import library.model.Book;
import library.model.LoanRecord;
import library.model.Member;
import library.model.WaitRequest;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

public class LibraryIndex {
    private final HashMap<String, Book> booksById = new HashMap<>();
    private final HashMap<String, Member> membersById = new HashMap<>();
    private final HashMap<String, List<LoanRecord>> loansByMember = new HashMap<>();
    private final HashMap<String, MinHeapQueue<WaitRequest>> waitQueuesByBook = new HashMap<>();

    private final AvlTree<String, Book> bookTreeById = new AvlTree<>(LibraryIndex::compareBookIds);
    private final AvlTree<String, Book> bookTreeByTitle = new AvlTree<>();

    public static String normalizeId(String raw) {
        return raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
    }

    /**
     * So sanh ma sach theo thu tu tu nhien: UTE1 < UTE2 < ... < UTE9 < UTE10 < ... < UTE10000.
     * Dam bao quan he thu tu toan phan (transitive, antisymmetric) cho cay AVL.
     */
    public static int compareBookIds(String a, String b) {
        if (a.equals(b)) return 0;
        int sa = numericSuffixStart(a);
        int sb = numericSuffixStart(b);

        String pa = a.substring(0, sa);
        String pb = b.substring(0, sb);
        int cmpPrefix = pa.compareTo(pb);
        if (cmpPrefix != 0) return cmpPrefix;

        if (sa == a.length() && sb == b.length()) return 0;

        int na = skipLeadingZeros(a, sa);
        int nb = skipLeadingZeros(b, sb);
        int lenA = a.length() - na;
        int lenB = b.length() - nb;
        if (lenA != lenB) return Integer.compare(lenA, lenB);

        for (int i = 0; i < lenA; i++) {
            char ca = a.charAt(na + i);
            char cb = b.charAt(nb + i);
            if (ca != cb) return Character.compare(ca, cb);
        }
        return a.compareTo(b);
    }

    private static int numericSuffixStart(String s) {
        int idx = s.length();
        while (idx > 0 && s.charAt(idx - 1) >= '0' && s.charAt(idx - 1) <= '9') {
            idx--;
        }
        // Chi coi la hau to so neu co it nhat 1 chu so
        return idx < s.length() ? idx : s.length();
    }

    private static int skipLeadingZeros(String s, int start) {
        int i = start;
        while (i < s.length() - 1 && s.charAt(i) == '0') {
            i++;
        }
        return i;
    }

    /** Chuan hoa chuoi: bo dau tieng Viet (NFD), doi d/D co gach -> d, thuong hoa, gon khoang trang. */
    public static String normalizeText(String input) {
        if (input == null) return "";
        String nfd = Normalizer.normalize(input.trim(), Normalizer.Form.NFD);
        String noMarks = nfd.replaceAll("\\p{M}+", "");
        return noMarks
                .replace('đ', 'd')
                .replace('Đ', 'd')
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ");
    }

    public static String titleKey(Book b) {
        return normalizeText(b.getTitle()) + "#" + normalizeId(b.getBookId());
    }

    public boolean addBookIndex(Book book) {
        String id = normalizeId(book.getBookId());
        if (booksById.containsKey(id)) return false;
        booksById.put(id, book);
        bookTreeById.put(id, book);
        bookTreeByTitle.put(titleKey(book), book);
        return true;
    }

    public Book findBookById(String bookId) {
        String id = normalizeId(bookId);
        return id.isEmpty() ? null : booksById.get(id);
    }

    public Book findBookByIdAvl(String bookId) {
        String id = normalizeId(bookId);
        return id.isEmpty() ? null : bookTreeById.get(id);
    }

    public List<Book> findBooksByTitlePrefix(String prefix) {
        if (prefix == null) return List.of();
        String p = normalizeText(prefix);
        if (p.isEmpty()) return bookTreeByTitle.inorderValues();

        String high = p + "\uffff";
        List<Book> raw = bookTreeByTitle.rangeValues(p, high);
        List<Book> result = new ArrayList<>();
        for (Book b : raw) {
            if (normalizeText(b.getTitle()).startsWith(p)) {
                result.add(b);
            }
        }
        return result;
    }

    public Book removeBookIndex(String bookId) {
        String id = normalizeId(bookId);
        Book b = booksById.remove(id);
        if (b == null) return null;
        bookTreeById.remove(id);
        bookTreeByTitle.remove(titleKey(b));
        waitQueuesByBook.remove(id);
        return b;
    }

    public void updateTitleIndex(Book book, String oldTitleKey) {
        bookTreeByTitle.remove(oldTitleKey);
        bookTreeByTitle.put(titleKey(book), book);
    }

    public boolean registerMember(Member m) {
        String id = normalizeId(m.getMemberId());
        if (membersById.containsKey(id)) return false;
        membersById.put(id, m);
        loansByMember.put(id, new ArrayList<>());
        return true;
    }

    public Member findMemberById(String memberId) {
        String id = normalizeId(memberId);
        return id.isEmpty() ? null : membersById.get(id);
    }

    public Collection<Member> getAllMembers() { return membersById.values(); }

    public void addLoanToMember(String memberId, LoanRecord rec) {
        String id = normalizeId(memberId);
        loansByMember.computeIfAbsent(id, k -> new ArrayList<>()).add(rec);
    }

    public List<LoanRecord> getLoansOfMember(String memberId) {
        String id = normalizeId(memberId);
        return loansByMember.getOrDefault(id, List.of());
    }

    public void enqueueWait(String bookId, WaitRequest req) {
        String id = normalizeId(bookId);
        waitQueuesByBook.computeIfAbsent(id, k -> new MinHeapQueue<>()).offer(req);
    }

    public WaitRequest pollWait(String bookId) {
        String id = normalizeId(bookId);
        MinHeapQueue<WaitRequest> q = waitQueuesByBook.get(id);
        return (q == null || q.isEmpty()) ? null : q.poll();
    }

    public AvlTree<String, Book> getBookTreeById() { return bookTreeById; }
    public AvlTree<String, Book> getBookTreeByTitle() { return bookTreeByTitle; }
    public HashMap<String, Book> getBooksById() { return booksById; }
}
