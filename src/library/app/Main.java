package library.app;

import library.model.Book;
import library.model.LoanRecord;
import library.model.Member;
import library.service.LibraryIndex;
import library.service.LibraryService;
import library.service.LibraryService.LoanFilter;
import library.service.StorageManager;
import library.service.StorageManager.ImportResult;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Scanner;

public class Main {
    private static final Path BOOKS_CSV = Path.of("data", "books.csv");
    private static final Path LOANS_CSV = Path.of("data", "loans.csv");
    private static final Path SAMPLE_CSV = Path.of("data", "books_sample.csv");
    private static final Path BOOKS_EXPORT_CSV = Path.of("data", "books_export.csv");
    private static final Path LOANS_EXPORT_CSV = Path.of("data", "loans_export.csv");

    private static final int PAGE_SIZE = 50;
    private static final int AUTO_TABLE_THRESHOLD = 20;

    public static void main(String[] args) {
        LibraryIndex index = new LibraryIndex();
        LibraryService service = new LibraryService(index);
        StorageManager storage = new StorageManager();

        loadInitialData(service, index, storage);

        Scanner sc = new Scanner(System.in, StandardCharsets.UTF_8);

        while (true) {
            long today = LibraryService.todayEpochDay();
            System.out.println("\n=== HE THONG QUAN LY THU VIEN (DASA230179) ===");
            System.out.println("Ngay hien tai (VN): " + LoanRecord.formatDate(today)
                    + " | Han muon mac dinh: " + LibraryService.DEFAULT_LOAN_DAYS + " ngay");
            System.out.println("1. Thong tin sach trong thu vien (duyet AVL theo ma - phan trang)");
            System.out.println("2. Tim sach theo ma (AVL O(log n))");
            System.out.println("3. Tim sach theo tien to ten (khong phan biet hoa/thuong, dau)");
            System.out.println("4. Them sach (trung ma -> cong so luong)");
            System.out.println("5. Sua / Xoa sach");
            System.out.println("6. Muon sach (cap phieu PM-x)");
            System.out.println("7. Tra sach (nhap ma phieu PM-x)");
            System.out.println("8. Danh sach nguoi muon / tra sach (co loc)");
            System.out.println("9. Top 10 sach duoc muon nhieu nhat (MinHeapQueue)");
            System.out.println("10. Nhap / Xuat CSV (StorageManager)");
            System.out.println("0. Thoat");

            int choice = readIntInRange(sc, "Chon chuc nang (0-10): ", 0, 10);
            today = LibraryService.todayEpochDay();

            try {
                switch (choice) {
                    case 1 -> handleListBooks(index, sc);
                    case 2 -> handleFindById(service, sc);
                    case 3 -> handleFindByPrefix(service, index, sc);
                    case 4 -> handleAddBook(service, index, storage, sc);
                    case 5 -> handleEditOrDeleteBook(service, index, storage, sc);
                    case 6 -> handleBorrowBook(service, index, storage, sc, today);
                    case 7 -> handleReturnBook(service, index, storage, sc, today);
                    case 8 -> handleListLoans(service, index, sc, today);
                    case 9 -> handleTopBorrowed(service);
                    case 10 -> handleCsvMenu(service, index, storage, sc);
                    case 0 -> {
                        saveAll(storage, service, index);
                        System.out.println("Da luu du lieu. Tam biet!");
                        return;
                    }
                    default -> System.out.println("Lua chon khong hop le.");
                }
            } catch (Exception ex) {
                System.out.println("Loi: " + ex.getMessage());
            }
        }
    }

    private static void loadInitialData(LibraryService service, LibraryIndex index, StorageManager storage) {
        try {
            if (Files.exists(BOOKS_CSV)) {
                ImportResult br = storage.importBooksCsv(BOOKS_CSV, service);
                System.out.printf("Da nap %d dau sach tu %s (loi bo qua: %d)%n",
                        br.addedNew(), BOOKS_CSV, br.skipped());
                for (String err : br.errors()) {
                    System.out.println("  [books.csv] " + err);
                }
            } else {
                storage.exportBooksCsv(BOOKS_CSV, index.getBookTreeById());
                System.out.println("Chua co " + BOOKS_CSV + ", da tao file trong moi.");
            }

            if (Files.exists(LOANS_CSV)) {
                ImportResult lr = storage.importLoansCsv(LOANS_CSV, service);
                service.syncAvailableCopiesFromActiveLoans();
                System.out.printf("Da nap %d phieu muon/tra tu %s (loi bo qua: %d)%n",
                        lr.addedNew(), LOANS_CSV, lr.skipped());
                for (String err : lr.errors()) {
                    System.out.println("  [loans.csv] " + err);
                }
            } else {
                storage.exportLoansCsv(LOANS_CSV, service.getAllLoanRecords(), index);
                System.out.println("Chua co " + LOANS_CSV + ", da tao file trong moi.");
            }
        } catch (IOException ex) {
            System.out.println("Canh bao doc/tao file du lieu: " + ex.getMessage());
        }
    }

    private static void saveBooks(StorageManager storage, LibraryIndex index) {
        try {
            storage.exportBooksCsv(BOOKS_CSV, index.getBookTreeById());
        } catch (IOException ex) {
            System.out.println("Loi tu dong ghi " + BOOKS_CSV + ": " + ex.getMessage());
        }
    }

    private static void saveLoans(StorageManager storage, LibraryService service, LibraryIndex index) {
        try {
            storage.exportLoansCsv(LOANS_CSV, service.getAllLoanRecords(), index);
        } catch (IOException ex) {
            System.out.println("Loi tu dong ghi " + LOANS_CSV + ": " + ex.getMessage());
        }
    }

    private static void saveAll(StorageManager storage, LibraryService service, LibraryIndex index) {
        saveBooks(storage, index);
        saveLoans(storage, service, index);
    }

    private static void handleListBooks(LibraryIndex index, Scanner sc) {
        List<Book> books = index.getBookTreeById().inorderValues();
        if (books.isEmpty()) {
            System.out.println("Thu vien hien chua co sach.");
            return;
        }
        displayBooksPaginated(books, index, sc, true);
    }

    private static void displayBooksPaginated(List<Book> books, LibraryIndex index, Scanner sc, boolean showTreeStats) {
        int totalPages = (books.size() + PAGE_SIZE - 1) / PAGE_SIZE;
        int page = 0;

        while (true) {
            int start = page * PAGE_SIZE;
            int end = Math.min(start + PAGE_SIZE, books.size());

            StringBuilder sb = new StringBuilder();
            sb.append(String.format("%n--- Trang %d/%d (%d-%d / %d) ---%n",
                    page + 1, totalPages, start + 1, end, books.size()));
            appendBooksTable(sb, books.subList(start, end));
            System.out.print(sb);

            if (showTreeStats) {
                System.out.printf("Tong so dau sach: %d | AVL hop le: %s | Chieu cao cay: %d%n",
                        books.size(),
                        index.getBookTreeById().isValidAvl() ? "Co" : "Khong",
                        index.getBookTreeById().height());
            }

            if (totalPages == 1) {
                break;
            }

            System.out.print("[n: Sau | p: Truoc | 1-" + totalPages + ": Nhay | 0: Thoat]: ");
            String cmd = sc.nextLine().trim().toLowerCase();

            if (cmd.equals("0") || cmd.equals("q")) {
                break;
            } else if (cmd.equals("n")) {
                if (page + 1 < totalPages) page++;
                else System.out.println("Dang o trang cuoi.");
            } else if (cmd.equals("p")) {
                if (page > 0) page--;
                else System.out.println("Dang o trang dau.");
            } else {
                try {
                    int target = Integer.parseInt(cmd);
                    if (target >= 1 && target <= totalPages) page = target - 1;
                    else System.out.println("Trang phai tu 1 den " + totalPages);
                } catch (NumberFormatException ex) {
                    System.out.println("Lenh khong hop le.");
                }
            }
        }
    }

    private static void handleFindById(LibraryService service, Scanner sc) {
        String id = readNonBlank(sc, "Nhap ma sach (vd UTE1): ");
        Book b = service.findBookByIdAvl(id);
        if (b == null) {
            System.out.println("Khong tim thay sach co ma: " + LibraryIndex.normalizeId(id));
        } else {
            printBooksTable(List.of(b));
        }
    }

    private static void handleFindByPrefix(LibraryService service, LibraryIndex index, Scanner sc) {
        System.out.print("Nhap tien to ten sach (vd: toan, dac, cau truc): ");
        String prefix = sc.nextLine();
        List<Book> found = service.searchByTitlePrefix(prefix);
        if (found.isEmpty()) {
            System.out.println("Khong tim thay sach phu hop.");
        } else {
            System.out.println("Tim thay " + found.size() + " dau sach:");
            if (found.size() <= PAGE_SIZE) {
                printBooksTable(found);
            } else {
                displayBooksPaginated(found, index, sc, false);
            }
        }
    }

    private static void handleAddBook(LibraryService service, LibraryIndex index, StorageManager storage, Scanner sc) {
        String id = LibraryIndex.normalizeId(readNonBlank(sc, "Nhap ma sach (vd UTE1): "));
        Book existing = service.findBookByIdAvl(id);

        if (existing != null) {
            System.out.println("Ma sach [" + existing.getBookId() + "] da ton tai:");
            printBooksTable(List.of(existing));
            int delta = readPositiveInt(sc, "Nhap so luong them (> 0): ");
            service.addStock(existing.getBookId(), delta);
            saveBooks(storage, index);
            System.out.printf("Da cong them %d cuon! Hien tai con %d/%d cuon (da tu dong luu).%n",
                    delta, existing.getAvailableCopies(), existing.getTotalCopies());
            return;
        }

        String title = readNonBlank(sc, "Ten sach: ");
        String author = readNonBlank(sc, "Tac gia: ");
        int publishYear = readPublishYear(sc, "Nam XB (" + Book.MIN_PUBLISH_YEAR + "-" + Book.maxPublishYear() + "): ");
        int copies = readPositiveInt(sc, "So luong (> 0): ");

        Book newBook = new Book(id, title, author, publishYear, copies);
        if (service.addNewBook(newBook)) {
            saveBooks(storage, index);
            System.out.println("Them sach moi thanh cong (da tu dong luu)!");
            printBooksTable(List.of(newBook));
        } else {
            System.out.println("Khong the them sach (ma bi trung).");
        }
    }

    private static void handleEditOrDeleteBook(LibraryService service, LibraryIndex index, StorageManager storage, Scanner sc) {
        System.out.println("1. Sua thong tin sach");
        System.out.println("2. Xoa sach");
        System.out.println("0. Quay lai");
        int sub = readIntInRange(sc, "Chon (0-2): ", 0, 2);
        if (sub == 0) return;

        List<Book> books = index.getBookTreeById().inorderValues();
        if (books.isEmpty()) {
            System.out.println("Thu vien hien chua co sach nao.");
            return;
        }

        if (books.size() <= AUTO_TABLE_THRESHOLD) {
            printBooksTable(books);
        }

        Book existing = promptBookSelection(service, index, books, sc, "Nhap ma sach");
        if (existing == null) return;

        if (sub == 1) {
            System.out.println("Thong tin hien tai:");
            printBooksTable(List.of(existing));
            String newTitle = readNonBlank(sc, "Ten sach moi: ");
            String newAuthor = readNonBlank(sc, "Tac gia moi: ");
            int newYear = readPublishYear(sc, "Nam XB moi (" + Book.MIN_PUBLISH_YEAR + "-" + Book.maxPublishYear() + "): ");
            if (service.updateBook(existing.getBookId(), newTitle, newAuthor, newYear)) {
                saveAll(storage, service, index);
                System.out.println("Cap nhat thong tin sach thanh cong (da tu dong luu)!");
                printBooksTable(List.of(existing));
            } else {
                System.out.println("Khong cap nhat duoc thong tin sach.");
            }
        } else {
            if (service.deleteBook(existing.getBookId())) {
                saveBooks(storage, index);
                System.out.println("Da xoa sach [" + existing.getBookId() + "] khoi thu vien (da tu dong luu).");
            } else {
                System.out.println("Khong xoa duoc sach.");
            }
        }
    }

    private static void handleBorrowBook(LibraryService service, LibraryIndex index, StorageManager storage,
                                         Scanner sc, long today) {
        String mssv = LibraryIndex.normalizeId(readNonBlank(sc, "Nhap MSSV: "));

        Member m = service.findMember(mssv);
        if (m == null) {
            System.out.println("MSSV chua co trong he thong.");
            String fullName = readNonBlank(sc, "Nhap ho ten sinh vien: ");
            service.registerIfAbsent(mssv, fullName, 3);
            m = service.findMember(mssv);
            System.out.println("Da dang ky doc gia: [" + m.getMemberId() + "] " + m.getFullName());
        } else {
            System.out.println("Doc gia: [" + m.getMemberId() + "] " + m.getFullName()
                    + " | Dang muon: " + m.getActiveLoans() + "/" + LibraryService.MAX_LOANS_PER_MEMBER);
        }

        List<Book> books = index.getBookTreeById().inorderValues();
        if (books.isEmpty()) {
            System.out.println("Thu vien hien khong co sach de muon.");
            return;
        }
        if (books.size() <= AUTO_TABLE_THRESHOLD) {
            System.out.println("\nDanh sach sach hien co:");
            printBooksTable(books);
        }

        while (true) {
            Book b = promptBookSelection(service, index, books, sc, "Nhap ma sach muon muon");
            if (b == null) return;

            if (b.getAvailableCopies() <= 0) {
                System.out.println("Sach [" + b.getBookId() + "] hien da het ban co san (Con: 0/"
                        + b.getTotalCopies() + "). Vui long chon sach khac.");
                continue;
            }

            String result = service.borrowBook(mssv, b.getBookId(), today, LibraryService.DEFAULT_LOAN_DAYS);
            System.out.println(result);
            if (result.startsWith("THANH CONG!")) {
                saveAll(storage, service, index);
            }
            return;
        }
    }

    private static Book promptBookSelection(LibraryService service, LibraryIndex index, List<Book> books,
                                            Scanner sc, String label) {
        String hint = (books.size() > AUTO_TABLE_THRESHOLD)
                ? " (go 'ds' de xem phan trang, '0' de quay lai): "
                : " (0 de quay lai): ";
        while (true) {
            String raw = readNonBlank(sc, label + hint);
            if (raw.equals("0")) {
                System.out.println("Da huy thao tac.");
                return null;
            }
            if (raw.equalsIgnoreCase("ds")) {
                displayBooksPaginated(books, index, sc, false);
                continue;
            }
            Book b = service.findBookByIdAvl(raw);
            if (b == null) {
                System.out.println("Khong tim thay sach co ma: " + LibraryIndex.normalizeId(raw)
                        + ". Vui long nhap lai.");
                continue;
            }
            return b;
        }
    }

    private static void handleReturnBook(LibraryService service, LibraryIndex index, StorageManager storage,
                                         Scanner sc, long today) {
        String mssv = LibraryIndex.normalizeId(readNonBlank(sc, "Nhap MSSV: "));
        Member m = service.findMember(mssv);
        if (m == null) {
            System.out.println("Khong tim thay sinh vien co MSSV: " + mssv);
            return;
        }

        List<LoanRecord> memberLoans = service.getLoansOfMember(mssv);
        if (memberLoans.isEmpty()) {
            System.out.println("Sinh vien [" + mssv + "] " + m.getFullName() + " chua tung muon sach nao.");
            return;
        }

        System.out.println("\nLich su phieu muon cua [" + m.getMemberId() + "] " + m.getFullName() + ":");
        printLoansTable(memberLoans, index, today);

        if (service.getActiveLoansOfMember(mssv).isEmpty()) {
            System.out.println("Sinh vien hien khong co phieu sach nao dang muon.");
            return;
        }

        String recId = readNonBlank(sc, "Nhap ma phieu (vd PM-1) muon tra (0 de huy): ");
        if (recId.equals("0")) {
            System.out.println("Da huy thao tac tra sach.");
            return;
        }
        String result = service.returnBook(mssv, recId, today);
        System.out.println(result);
        if (result.startsWith("DA TRA")) {
            saveAll(storage, service, index);
        }
    }

    private static void handleListLoans(LibraryService service, LibraryIndex index, Scanner sc, long today) {
        System.out.println("1. Tat ca phieu muon / tra");
        System.out.println("2. Dang muon");
        System.out.println("3. Qua han");
        System.out.println("0. Quay lai");
        int sub = readIntInRange(sc, "Chon bo loc (0-3): ", 0, 3);
        if (sub == 0) return;

        LoanFilter filter = switch (sub) {
            case 2 -> LoanFilter.ACTIVE;
            case 3 -> LoanFilter.OVERDUE;
            default -> LoanFilter.ALL;
        };

        List<LoanRecord> records = service.getLoansByFilter(filter, today);
        if (records.isEmpty()) {
            String label = switch (filter) {
                case ALL -> "Chua co phieu muon / tra nao trong he thong.";
                case ACTIVE -> "Khong co phieu nao dang muon.";
                case OVERDUE -> "Khong co phieu nao qua han.";
            };
            System.out.println(label);
            return;
        }

        printLoansTable(records, index, today);
    }

    private static void handleTopBorrowed(LibraryService service) {
        List<Book> top10 = service.topBorrowedBooks(10);
        if (top10.isEmpty()) {
            System.out.println("Chua co du lieu sach.");
            return;
        }

        System.out.println("\n=== TOP 10 SACH DUOC MUON NHIEU NHAT (MinHeapQueue) ===");
        System.out.printf("%-4s | %-10s | %-32s | %-18s | %-6s | %-5s | %-10s | %-8s%n",
                "STT", "Ma sach", "Ten sach", "Tac gia", "Nam XB", "Con", "So luong", "Da muon");
        System.out.println("-".repeat(114));
        for (int i = 0; i < top10.size(); i++) {
            Book b = top10.get(i);
            System.out.printf("%-4d | %-10s | %-32s | %-18s | %-6d | %-5d | %-10d | %-8d%n",
                    i + 1,
                    cut(b.getBookId(), 10),
                    cut(b.getTitle(), 32),
                    cut(b.getAuthor(), 18),
                    b.getPublishYear(),
                    b.getAvailableCopies(),
                    b.getTotalCopies(),
                    b.getBorrowCount());
        }
    }

    private static void handleCsvMenu(LibraryService service, LibraryIndex index, StorageManager storage, Scanner sc)
            throws Exception {
        System.out.println("1. Nhap them sach tu " + SAMPLE_CSV);
        System.out.println("2. Xuat danh sach sach ra " + BOOKS_EXPORT_CSV);
        System.out.println("3. Xuat danh sach nguoi muon / tra ra " + LOANS_EXPORT_CSV);
        System.out.println("0. Quay lai");
        int sub = readIntInRange(sc, "Chon (0-3): ", 0, 3);
        if (sub == 0) return;

        switch (sub) {
            case 1 -> {
                if (!Files.exists(SAMPLE_CSV)) {
                    System.out.println("Khong tim thay file: " + SAMPLE_CSV.toAbsolutePath());
                    return;
                }
                ImportResult res = storage.importBooksCsv(SAMPLE_CSV, service);
                saveBooks(storage, index);
                System.out.printf("Nhap CSV hoan tat (%s) -> Them moi: %d | Cong so luong: %d | Loi bo qua: %d%n",
                        SAMPLE_CSV.toAbsolutePath(), res.addedNew(), res.mergedStock(), res.skipped());
                for (String err : res.errors()) {
                    System.out.println("  - " + err);
                }
            }
            case 2 -> {
                storage.exportBooksCsv(BOOKS_EXPORT_CSV, index.getBookTreeById());
                System.out.println("Da xuat danh sach sach ra: " + BOOKS_EXPORT_CSV.toAbsolutePath());
            }
            case 3 -> {
                storage.exportLoansCsv(LOANS_EXPORT_CSV, service.getAllLoanRecords(), index);
                System.out.println("Da xuat danh sach nguoi muon / tra ra: " + LOANS_EXPORT_CSV.toAbsolutePath());
            }
        }
    }

    private static void printBooksTable(List<Book> books) {
        if (books.isEmpty()) {
            System.out.println("Danh sach sach trong.");
            return;
        }
        StringBuilder sb = new StringBuilder();
        appendBooksTable(sb, books);
        System.out.print(sb);
    }

    private static void appendBooksTable(StringBuilder sb, List<Book> books) {
        sb.append(String.format("%-10s | %-32s | %-18s | %-6s | %-5s | %-10s | %-8s%n",
                "Ma sach", "Ten sach", "Tac gia", "Nam XB", "Con", "So luong", "Da muon"));
        sb.append("-".repeat(107)).append('\n');
        for (Book b : books) {
            sb.append(String.format("%-10s | %-32s | %-18s | %-6d | %-5d | %-10d | %-8d%n",
                    cut(b.getBookId(), 10),
                    cut(b.getTitle(), 32),
                    cut(b.getAuthor(), 18),
                    b.getPublishYear(),
                    b.getAvailableCopies(),
                    b.getTotalCopies(),
                    b.getBorrowCount()));
        }
    }

    private static void printLoansTable(List<LoanRecord> records, LibraryIndex index, long today) {
        System.out.printf("%-7s | %-10s | %-18s | %-10s | %-24s | %-10s | %-10s | %-22s%n",
                "Phieu", "MSSV", "Ho ten", "Ma sach", "Ten sach", "Ngay muon", "Han tra", "Trang thai");
        System.out.println("-".repeat(132));
        for (LoanRecord r : records) {
            Member m = index.findMemberById(r.getMemberId());
            Book b = index.findBookByIdAvl(r.getBookId());
            String memberName = (m == null) ? "(Khong ro)" : m.getFullName();
            String bookTitle = (b == null) ? "(Da xoa)" : b.getTitle();

            String status;
            if (r.isReturned()) {
                status = "Da tra (" + LoanRecord.formatDate(r.getReturnEpochDay()) + ")";
            } else if (r.isOverdue(today)) {
                status = "Qua han (" + r.overdueDays(today) + " ngay)";
            } else {
                status = "Dang muon";
            }

            System.out.printf("%-7s | %-10s | %-18s | %-10s | %-24s | %-10s | %-10s | %-22s%n",
                    cut(r.getRecordId(), 7),
                    cut(r.getMemberId(), 10),
                    cut(memberName, 18),
                    cut(r.getBookId(), 10),
                    cut(bookTitle, 24),
                    LoanRecord.formatDate(r.getBorrowEpochDay()),
                    LoanRecord.formatDate(r.getDueEpochDay()),
                    cut(status, 22));
        }
    }

    private static String readNonBlank(Scanner sc, String prompt) {
        while (true) {
            System.out.print(prompt);
            String s = sc.nextLine().trim();
            if (!s.isEmpty()) return s;
            System.out.println("Khong duoc de trong. Vui long nhap lai.");
        }
    }

    private static int readPositiveInt(Scanner sc, String prompt) {
        while (true) {
            System.out.print(prompt);
            String s = sc.nextLine().trim();
            try {
                int val = Integer.parseInt(s);
                if (val > 0) return val;
                System.out.println("Gia tri phai lon hon 0. Vui long nhap lai.");
            } catch (NumberFormatException e) {
                System.out.println("Vui long nhap so nguyen hop le.");
            }
        }
    }

    private static int readPublishYear(Scanner sc, String prompt) {
        return readIntInRange(sc, prompt, Book.MIN_PUBLISH_YEAR, Book.maxPublishYear());
    }

    private static int readIntInRange(Scanner sc, String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            String s = sc.nextLine().trim();
            try {
                int val = Integer.parseInt(s);
                if (val >= min && val <= max) return val;
                System.out.printf("Vui long nhap so trong khoang %d..%d.%n", min, max);
            } catch (NumberFormatException e) {
                System.out.println("Vui long nhap so nguyen hop le.");
            }
        }
    }

    private static String cut(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 3) + "...";
    }
}
