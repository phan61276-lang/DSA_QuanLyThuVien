# Hệ thống Quản lý Thư viện (Đề tài 1 – DASA230179 - Lớp: 01)

- Nhóm 13
- Đề tài 1: Quản Lý Thư Viện
- Thành viên:
  - 25133023 : Phan Vinh Hiển 
  - 25133037 : Đặng Khánh Linh 
  - 25133060 : Trần Văn Bá Quyền 


Ứng dụng console Java cài đặt các cấu trúc dữ liệu cốt lõi phục vụ quản lý thư viện quy mô lớn (hàng chục nghìn đầu sách), đọc/ghi tự động bằng file CSV (UTF-8), mượn/trả theo phiếu `PM-x` và thống kê Top 10 sách được mượn nhiều nhất.

---

## Cấu trúc thư mục dự án
```text
DoAnCuoiKiDSA/
├── src/library/
│   ├── app/
│   │   └── Main.java                 # Giao diện console (10 chức năng + phân trang)
│   ├── ds/
│   │   ├── AvlTree.java              # Cây AVL tự cài đặt (chèn/xóa/tìm O(log n), LL/RR/LR/RL, rangeValues)
│   │   └── MinHeapQueue.java         # Đống nhỏ nhất tự cài trên mảng (siftUp/siftDown)
│   ├── model/
│   │   ├── Book.java                 # Thực thể đầu sách
│   │   ├── BookStatus.java           # Enum trạng thái sách (AVAILABLE, BORROWED, RESERVED)
│   │   ├── LoanRecord.java           # Thực thể phiếu mượn/trả (PM-x)
│   │   ├── Member.java               # Thực thể độc giả / sinh viên (MSSV, mức ưu tiên)
│   │   └── WaitRequest.java          # Yêu cầu hàng đợi ưu tiên khi hết sách
│   └── service/
│       ├── LibraryIndex.java         # Chỉ mục kết hợp HashMap + 2 cây AVL (theo mã & theo tên chuẩn hóa)
│       ├── LibraryService.java       # Nghiệp vụ thêm/sửa/xóa, mượn/trả, lọc quá hạn, Top 10
│       └── StorageManager.java       # Đọc/ghi CSV UTF-8 (có escape/parse dấu ngoặc kép & bỏ BOM)
├── data/
│   ├── books.csv                     # Dữ liệu chính: 10.000 đầu sách (UTE1–UTE10000)
│   ├── loans.csv                     # Danh sách phiếu mượn/trả (tự nạp khi mở & tự lưu khi đổi)
│   └── books_sample.csv              # File mẫu 3 đầu sách (UTE11–UTE13) để thử chức năng nhập CSV (Case 10)
├── report/
│   ├── BAO_CAO_DO_AN.docx            # Báo cáo đồ án cuối kỳ (định dạng Word, đủ 6 mục)
│   ├── BAO_CAO_DO_AN.pptx
│   └── ĐỊNH HƯỚNG HỆ THỐNG QUẢN LÝ THƯ VIỆN.docx
├── bin/                              # Thư mục chứa file biên dịch (.class)
└── README.md
```

---

## Cấu trúc dữ liệu chính
- **`AvlTree<K, V>`** (`library.ds.AvlTree`): tự cài đặt đầy đủ chèn, xóa (lá, 1 con, 2 con), tìm `O(log n)`, 4 phép quay đơn/kép (`LL`, `RR`, `LR`, `RL`), duyệt trung tự, `rangeValues`, `kthKey`, `rank`, `floorKey`, `ceilingKey`, `isValidAvl()`. Hỗ trợ `Comparator` để sắp xếp mã sách theo thứ tự tự nhiên (`UTE1 < UTE2 < ... < UTE10 < ... < UTE10000`).
- **`MinHeapQueue<T>`** (`library.ds.MinHeapQueue`): đống nhỏ nhất tự cài đặt trên mảng động (`siftUp`/`siftDown` trong `O(log n)`), dùng cho thống kê **Top 10 sách mượn nhiều nhất** (`O(n log 10)`) và hàng đợi ưu tiên chờ mượn sách (`WaitRequest`).
- **`LibraryIndex`** (`library.service.LibraryIndex`): kết hợp `java.util.HashMap` (tra cứu nhanh độc giả, phiếu mượn đang hoạt động, bảng phụ theo mã sách) và **2 cây `AvlTree`** (một cây theo mã sách tự nhiên `O(log n)` và một cây theo tên chuẩn hóa Unicode NFD, bỏ dấu tiếng Việt, đổi `đ`/`Đ` → `d` để tìm tiền tố bằng `rangeValues`).

---

## Dữ liệu mẫu & lưu trữ tự động (CSV – UTF-8)
- **`data/books.csv`**: hiện chứa **10.000 đầu sách** (`UTE1`–`UTE10000`). Chương trình tự nạp khi khởi động và **tự động ghi lại** sau mọi thao tác thêm/sửa/xóa/mượn/trả/nhập CSV và khi thoát (`0`).
  ```csv
  bookId,title,author,publishYear,availableCopies,totalCopies,borrowCount
  UTE1,Toán 1,Phạm Minh D,2005,3,10,57
  ```
- **`data/loans.csv`**: lưu danh sách phiếu mượn/trả `PM-x` (tự nạp lại khi mở, đồng bộ lại tồn kho `availableCopies` để tránh trừ hai lần và tiếp nối số thứ tự mã phiếu `PM-x`).
  ```csv
  recordId,memberId,memberName,bookId,bookTitle,borrowDate,dueDate,returnDate,status
  PM-1,222,hienn,UTE88,Lập trình Java nâng cao (Tập 3),25/12/2026,24/04/2027,,BORROWED
  ```
- **`data/books_sample.csv`**: file mẫu 3 đầu sách (`UTE11`–`UTE13`) dùng để kiểm thử chức năng nhập thêm/cộng dồn từ CSV ở Case 10.
- **`data/books_export.csv` / `data/loans_export.csv`**: file báo cáo xuất ra khi chạy Case 10.
- Ngày hiện tại lấy theo múi giờ `Asia/Ho_Chi_Minh`, hiển thị `dd/MM/yyyy`, hạn trả mặc định = ngày mượn + **120 ngày**, giới hạn tối đa **5 cuốn đang mượn/sinh viên**.

---

## Hướng dẫn Biên dịch & Chạy (JDK 17+ / khuyến nghị JDK 21)

Mở PowerShell tại thư mục gốc dự án (`doan`):

```powershell
# (Tùy chọn) Bật UTF-8 trên Windows PowerShell để hiển thị tiếng Việt chuẩn
chcp 65001

# Biên dịch toàn bộ mã nguồn từ src sang bin
javac -encoding UTF-8 -d bin (Get-ChildItem -Recurse -Filter *.java src | ForEach-Object { $_.FullName })

# Chạy chương trình
java "-Dfile.encoding=UTF-8" -cp bin library.app.Main
```

---

## Danh sách 10 chức năng
1. **Thông tin sách trong thư viện:** duyệt `AvlTree` theo mã sách tự nhiên, phân trang 50 dòng/trang.
2. **Tìm sách theo mã:** tra cứu trên `AvlTree` với độ phức tạp `O(log n)`.
3. **Tìm sách theo tiền tố tên:** chuẩn hóa Unicode NFD, không phân biệt hoa/thường và dấu tiếng Việt (`đ`/`Đ` → `d`); dùng `rangeValues` trên cây AVL phụ.
4. **Thêm sách:** hỗ trợ gõ `auto` để tự sinh mã `UTE<n>`; nếu trùng mã thì cộng thêm số lượng (`> 0`).
5. **Sửa / Xóa sách:** sửa tên/tác giả/năm XB (cập nhật đồng bộ chỉ mục tên); chặn xóa nếu sách đang được mượn.
6. **Mượn sách:** nhập MSSV (tự hỏi họ tên nếu sinh viên mới), cấp phiếu `PM-x`.
7. **Trả sách:** nhập MSSV → hiển thị các phiếu đang mượn → nhập đúng mã phiếu `PM-x` để trả.
8. **Danh sách người mượn / trả sách:** lọc theo `Tất cả` / `Đang mượn` / `Quá hạn`.
9. **Top 10 sách được mượn nhiều nhất:** dùng `MinHeapQueue` kích thước `k = 10` (`O(n log 10)`).
10. **Nhập / Xuất CSV (`StorageManager`):** nhập `data/books_sample.csv`, xuất `data/books_export.csv` và `data/loans_export.csv`.<br>
0\. **Thoát:** tự động lưu lại toàn bộ dữ liệu trước khi đóng chương trình.
