package library.model;

import java.time.Year;
import java.time.ZoneId;
import java.util.Locale;
import java.util.Objects;

public class Book implements Comparable<Book> {
    public static final int MIN_PUBLISH_YEAR = 1000;
    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final String bookId;
    private String title;
    private String author;
    private int publishYear;
    private int totalCopies;
    private int availableCopies;
    private int borrowCount;
    private BookStatus status;

    public Book(String bookId, String title, String author, int publishYear, int totalCopies) {
        this(bookId, title, author, publishYear, totalCopies, 0);
    }

    public Book(String bookId, String title, String author, int publishYear, int totalCopies, int borrowCount) {
        this(bookId, title, author, publishYear, totalCopies, totalCopies, borrowCount);
    }

    public Book(String bookId, String title, String author, int publishYear,
                int availableCopies, int totalCopies, int borrowCount) {
        if (bookId == null || bookId.isBlank()) throw new IllegalArgumentException("Ma sach khong duoc de trong");
        if (title == null || title.isBlank()) throw new IllegalArgumentException("Ten sach khong duoc de trong");
        if (author == null || author.isBlank()) throw new IllegalArgumentException("Tac gia khong duoc de trong");
        validatePublishYear(publishYear);
        if (totalCopies < 1) throw new IllegalArgumentException("So luong phai >= 1");
        if (availableCopies < 0 || availableCopies > totalCopies) {
            throw new IllegalArgumentException("So ban con phai trong khoang 0.." + totalCopies);
        }
        if (borrowCount < 0) throw new IllegalArgumentException("So luot muon khong duoc am");

        this.bookId = bookId.trim().toUpperCase(Locale.ROOT);
        this.title = title.trim();
        this.author = author.trim();
        this.publishYear = publishYear;
        this.totalCopies = totalCopies;
        this.availableCopies = availableCopies;
        this.borrowCount = borrowCount;
        this.status = (availableCopies == 0) ? BookStatus.BORROWED : BookStatus.AVAILABLE;
    }

    public static int maxPublishYear() {
        return Year.now(VN_ZONE).getValue();
    }

    public static void validatePublishYear(int publishYear) {
        int maxYear = maxPublishYear();
        if (publishYear < MIN_PUBLISH_YEAR || publishYear > maxYear) {
            throw new IllegalArgumentException("Nam xuat ban phai trong khoang " + MIN_PUBLISH_YEAR + ".." + maxYear);
        }
    }

    public String getBookId() { return bookId; }
    public String getTitle() { return title; }
    public String getAuthor() { return author; }
    public int getPublishYear() { return publishYear; }
    public int getTotalCopies() { return totalCopies; }
    public int getAvailableCopies() { return availableCopies; }
    public int getBorrowCount() { return borrowCount; }
    public BookStatus getStatus() { return status; }

    public void setTitle(String title) {
        if (title == null || title.isBlank()) throw new IllegalArgumentException("Ten sach khong duoc de trong");
        this.title = title.trim();
    }

    public void setAuthor(String author) {
        if (author == null || author.isBlank()) throw new IllegalArgumentException("Tac gia khong duoc de trong");
        this.author = author.trim();
    }

    public void setPublishYear(int publishYear) {
        validatePublishYear(publishYear);
        this.publishYear = publishYear;
    }

    public void setStatus(BookStatus status) {
        if (status != null) this.status = status;
    }

    public void addCopies(int delta) {
        if (delta < 1) throw new IllegalArgumentException("So luong cong them phai > 0");
        this.totalCopies += delta;
        this.availableCopies += delta;
        if (this.availableCopies > 0 && this.status == BookStatus.BORROWED) {
            this.status = BookStatus.AVAILABLE;
        }
    }

    public boolean borrowOne() {
        if (availableCopies <= 0) return false;
        availableCopies--;
        borrowCount++;
        status = (availableCopies == 0) ? BookStatus.BORROWED : BookStatus.AVAILABLE;
        return true;
    }

    /** Dung khi nap phieu dang muon tu file de dong bo so ban con (khong cong them borrowCount). */
    public void setAvailableCopiesForSync(int availableCopies) {
        if (availableCopies < 0) availableCopies = 0;
        if (availableCopies > totalCopies) availableCopies = totalCopies;
        this.availableCopies = availableCopies;
        this.status = (this.availableCopies == 0) ? BookStatus.BORROWED : BookStatus.AVAILABLE;
    }

    public void returnOne() {
        if (availableCopies < totalCopies) {
            availableCopies++;
            if (status == BookStatus.BORROWED) status = BookStatus.AVAILABLE;
        }
    }

    @Override
    public int compareTo(Book other) {
        return this.bookId.compareTo(other.bookId);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Book b)) return false;
        return bookId.equals(b.bookId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(bookId);
    }

    @Override
    public String toString() {
        return String.format("[%s] %s | %s | %d | Con: %d | So luong: %d | Da muon: %d",
                bookId, title, author, publishYear, availableCopies, totalCopies, borrowCount);
    }
}
