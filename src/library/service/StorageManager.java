package library.service;

import library.ds.AvlTree;
import library.model.Book;
import library.model.LoanRecord;
import library.model.Member;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class StorageManager {
    public record ImportResult(int addedNew, int mergedStock, int skipped, List<String> errors) {}

    public void exportBooksCsv(Path path, AvlTree<String, Book> tree) throws IOException {
        Path parent = path.getParent();
        if (parent != null) Files.createDirectories(parent);

        StringBuilder sb = new StringBuilder();
        sb.append("bookId,title,author,publishYear,availableCopies,totalCopies,borrowCount\n");
        for (Book b : tree.inorderValues()) {
            sb.append(escapeCsv(b.getBookId())).append(',')
              .append(escapeCsv(b.getTitle())).append(',')
              .append(escapeCsv(b.getAuthor())).append(',')
              .append(b.getPublishYear()).append(',')
              .append(b.getAvailableCopies()).append(',')
              .append(b.getTotalCopies()).append(',')
              .append(b.getBorrowCount()).append('\n');
        }
        try (BufferedWriter bw = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            bw.write(sb.toString());
        }
    }

    public ImportResult importBooksCsv(Path path, LibraryService service) throws IOException {
        int addedNew = 0;
        int mergedStock = 0;
        int skipped = 0;
        List<String> errors = new ArrayList<>();

        try (BufferedReader br = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            String line;
            int lineNo = 0;
            while ((line = br.readLine()) != null) {
                lineNo++;
                if (lineNo == 1 && line.startsWith("\uFEFF")) {
                    line = line.substring(1);
                }
                if (line.isBlank()) continue;

                if (lineNo == 1 && line.toLowerCase().contains("bookid")) {
                    continue;
                }

                try {
                    List<String> cols = parseCsvLine(line);
                    if (cols.size() < 5) {
                        skipped++;
                        errors.add("Dong " + lineNo + ": thieu cot (can it nhat 5 cot).");
                        continue;
                    }

                    String id = cols.get(0).trim();
                    String title = cols.get(1).trim();
                    String author = cols.get(2).trim();
                    int publishYear = Integer.parseInt(cols.get(3).trim());
                    int availableCopies;
                    int totalCopies;
                    int borrowCount = 0;

                    if (cols.size() >= 7) {
                        // Format moi: bookId,title,author,publishYear,availableCopies,totalCopies,borrowCount
                        availableCopies = Integer.parseInt(cols.get(4).trim());
                        totalCopies = Integer.parseInt(cols.get(5).trim());
                        if (!cols.get(6).trim().isEmpty()) {
                            borrowCount = Integer.parseInt(cols.get(6).trim());
                        }
                    } else {
                        // Tuong thich file cu 5/6 cot: bookId,title,author,publishYear,totalCopies[,borrowCount]
                        totalCopies = Integer.parseInt(cols.get(4).trim());
                        availableCopies = totalCopies;
                        if (cols.size() >= 6 && !cols.get(5).trim().isEmpty()) {
                            borrowCount = Integer.parseInt(cols.get(5).trim());
                        }
                    }

                    Book b = new Book(id, title, author, publishYear, availableCopies, totalCopies, borrowCount);
                    if (service.addOrMergeFromImport(b)) addedNew++;
                    else mergedStock++;
                } catch (Exception ex) {
                    skipped++;
                    errors.add("Dong " + lineNo + ": " + ex.getMessage());
                }
            }
        }
        return new ImportResult(addedNew, mergedStock, skipped, errors);
    }

    public void exportLoansCsv(Path path, List<LoanRecord> records, LibraryIndex index) throws IOException {
        Path parent = path.getParent();
        if (parent != null) Files.createDirectories(parent);

        StringBuilder sb = new StringBuilder();
        sb.append("recordId,memberId,memberName,bookId,bookTitle,borrowDate,dueDate,returnDate,status\n");
        for (LoanRecord r : records) {
            Member m = index.findMemberById(r.getMemberId());
            Book b = index.findBookByIdAvl(r.getBookId());
            String memberName = (m == null) ? "" : m.getFullName();
            String bookTitle = (b == null) ? "" : b.getTitle();
            String returnDate = r.isReturned() ? LoanRecord.formatDate(r.getReturnEpochDay()) : "";
            String status = r.isReturned() ? "RETURNED" : "BORROWED";

            sb.append(escapeCsv(r.getRecordId())).append(',')
              .append(escapeCsv(r.getMemberId())).append(',')
              .append(escapeCsv(memberName)).append(',')
              .append(escapeCsv(r.getBookId())).append(',')
              .append(escapeCsv(bookTitle)).append(',')
              .append(LoanRecord.formatDate(r.getBorrowEpochDay())).append(',')
              .append(LoanRecord.formatDate(r.getDueEpochDay())).append(',')
              .append(returnDate).append(',')
              .append(status).append('\n');
        }
        try (BufferedWriter bw = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            bw.write(sb.toString());
        }
    }

    public ImportResult importLoansCsv(Path path, LibraryService service) throws IOException {
        int loaded = 0;
        int skipped = 0;
        List<String> errors = new ArrayList<>();

        try (BufferedReader br = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            String line;
            int lineNo = 0;
            while ((line = br.readLine()) != null) {
                lineNo++;
                if (lineNo == 1 && line.startsWith("\uFEFF")) {
                    line = line.substring(1);
                }
                if (line.isBlank()) continue;
                if (lineNo == 1 && line.toLowerCase().contains("recordid")) {
                    continue;
                }

                try {
                    List<String> cols = parseCsvLine(line);
                    if (cols.size() < 7) {
                        skipped++;
                        errors.add("Dong " + lineNo + ": thieu cot phieu muon/tra.");
                        continue;
                    }

                    String recordId = cols.get(0).trim();
                    String memberId = cols.get(1).trim();
                    String memberName = cols.get(2).trim();
                    String bookId = cols.get(3).trim();
                    // cols.get(4) = bookTitle (chi de de doc trong CSV)
                    long borrowDay = LoanRecord.parseDate(cols.get(5));
                    long dueDay = LoanRecord.parseDate(cols.get(6));
                    String returnDateStr = cols.size() >= 8 ? cols.get(7).trim() : "";
                    String statusStr = cols.size() >= 9 ? cols.get(8).trim().toUpperCase() : "";

                    LoanRecord rec = new LoanRecord(recordId, bookId, memberId, borrowDay, dueDay);
                    if (statusStr.equals("RETURNED") || !returnDateStr.isEmpty()) {
                        long retDay = returnDateStr.isEmpty() ? borrowDay : LoanRecord.parseDate(returnDateStr);
                        rec.markReturned(retDay);
                    }

                    if (service.restoreLoanFromStorage(rec, memberName)) {
                        loaded++;
                    } else {
                        skipped++;
                        errors.add("Dong " + lineNo + ": trung ma phieu " + recordId);
                    }
                } catch (Exception ex) {
                    skipped++;
                    errors.add("Dong " + lineNo + ": " + ex.getMessage());
                }
            }
        }
        return new ImportResult(loaded, 0, skipped, errors);
    }

    private String escapeCsv(String field) {
        if (field == null) return "";
        boolean needQuotes = field.contains(",") || field.contains("\"")
                || field.contains("\n") || field.contains("\r");
        if (!needQuotes) return field;
        return "\"" + field.replace("\"", "\"\"") + "\"";
    }

    private List<String> parseCsvLine(String line) {
        List<String> result = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        cur.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    cur.append(ch);
                }
            } else {
                if (ch == '"') {
                    inQuotes = true;
                } else if (ch == ',') {
                    result.add(cur.toString());
                    cur.setLength(0);
                } else {
                    cur.append(ch);
                }
            }
        }
        if (inQuotes) {
            throw new IllegalArgumentException("dau ngoac kep CSV khong dong");
        }
        result.add(cur.toString());
        return result;
    }
}
