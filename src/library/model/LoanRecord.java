package library.model;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class LoanRecord {
    public static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final String recordId;
    private final String bookId;
    private final String memberId;
    private final long borrowEpochDay;
    private final long dueEpochDay;
    private Long returnEpochDay;
    private boolean returned;

    public LoanRecord(String recordId, String bookId, String memberId, long borrowEpochDay, long dueEpochDay) {
        if (recordId == null || recordId.isBlank()) throw new IllegalArgumentException("Ma phieu khong hop le");
        if (bookId == null || bookId.isBlank()) throw new IllegalArgumentException("Ma sach khong hop le");
        if (memberId == null || memberId.isBlank()) throw new IllegalArgumentException("MSSV khong hop le");
        this.recordId = recordId.trim().toUpperCase(Locale.ROOT);
        this.bookId = bookId.trim().toUpperCase(Locale.ROOT);
        this.memberId = memberId.trim().toUpperCase(Locale.ROOT);
        this.borrowEpochDay = borrowEpochDay;
        this.dueEpochDay = dueEpochDay;
        this.returned = false;
    }

    public String getRecordId() { return recordId; }
    public String getBookId() { return bookId; }
    public String getMemberId() { return memberId; }
    public long getBorrowEpochDay() { return borrowEpochDay; }
    public long getDueEpochDay() { return dueEpochDay; }
    public Long getReturnEpochDay() { return returnEpochDay; }
    public boolean isReturned() { return returned; }

    public boolean isOverdue(long todayEpochDay) {
        return !returned && todayEpochDay > dueEpochDay;
    }

    public long overdueDays(long todayEpochDay) {
        return isOverdue(todayEpochDay) ? (todayEpochDay - dueEpochDay) : 0;
    }

    public void markReturned(long returnEpochDay) {
        this.returned = true;
        this.returnEpochDay = returnEpochDay;
    }

    public static String formatDate(long epochDay) {
        return LocalDate.ofEpochDay(epochDay).format(DATE_FMT);
    }

    public static long parseDate(String text) {
        return LocalDate.parse(text.trim(), DATE_FMT).toEpochDay();
    }

    @Override
    public String toString() {
        String state = returned
                ? ("Da tra (" + formatDate(returnEpochDay) + ")")
                : "Dang muon";
        return String.format("%s | Sach: %s | MSSV: %s | Muon: %s | Han: %s | %s",
                recordId, bookId, memberId, formatDate(borrowEpochDay), formatDate(dueEpochDay), state);
    }
}
