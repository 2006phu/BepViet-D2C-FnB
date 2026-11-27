# BẢNG PHÂN CHIA CÔNG VIỆC NHÓM — ĐỀ TÀI CUỐI KỲ
**Môn học:** Phát triển ứng dụng di động — HK1/2026-2027  
**Trường:** Đại học Tôn Đức Thắng (TDTU) — Khoa Công nghệ Thông tin  
**Đề tài:** Nền tảng Đặt món & Điều phối Giao hàng Tự động (**BếpViệt D2C Platform**)  

---

## 1. Thông tin thành viên & Tỷ lệ đóng góp

| STT | MSSV | Họ và tên | Mảng phụ trách chính | Nhiệm vụ chi tiết | Tỷ lệ đóng góp | Mức độ hoàn thành |
| :-: | :--- | :--- | :--- | :--- | :-: | :-: |
| 1 | `524H0121` | **Lê Phú** | **Kiến trúc Backend & Luồng Chủ quán** | Thiết kế kiến trúc tổng thể; xây dựng Backend API (`Express`, `node:sqlite`, `Socket.IO`); tích hợp Shipping Adapter (AhaMove/Lalamove); luồng **Chủ quán / Bếp** (chuông báo đơn, nổi bật ghi chú bếp, từ chối + hoàn tiền tự động, gọi Shipper, quản lý thực đơn/voucher/trạng thái & lịch mở cửa); kiểm thử Backend & ghép nối Realtime. | **50%** | **100%** |
| 2 | `524H0095` | **Vũ Giang Huy** | **Luồng Khách hàng Android, UML & Tài liệu** | Phân tích nghiệp vụ & thiết kế UML (Use Case, ERD, Sequence); xây dựng luồng **Khách hàng** trên Android Jetpack Compose (tùy biến Size/Topping, giỏ hàng tách dòng, báo giá ship tự động, áp Voucher, theo dõi lộ trình 4 mốc + Push Notification báo rung, đánh giá 1–5★, đặt lại đơn cũ); kiểm thử JUnit Android; biên soạn Báo cáo (Word/PDF), Slide thuyết trình & kịch bản Video demo. | **50%** | **100%** |

---

## 2. Ma trận phân công chi tiết theo từng Giai đoạn & Module (WBS)

| Mã CV | Hạng mục công việc | Module liên quan | Người phụ trách chính | Phối hợp / Review | Sản phẩm đầu ra | Trạng thái |
| :-: | :--- | :--- | :--- | :--- | :--- | :-: |
| W1.1 | Khảo sát yêu cầu đề tài, đặc tả nghiệp vụ & phân tích Use Case | Toàn hệ thống | Vũ Giang Huy | Lê Phú | Sơ đồ Use Case & đặc tả chức năng | Hoàn thành |
| W1.2 | Thiết kế kiến trúc hệ thống, mô hình CSDL 12 bảng (Physical ERD) & REST/Socket API | Toàn hệ thống | Lê Phú | Vũ Giang Huy | `fig7_1_system_architecture.png`, `fig5_1_physical_erd.png`, `database.js` | Hoàn thành |
| W2.1 | Cài đặt Backend Quản lý Thực đơn, Tùy chọn (Chọn 1 bắt buộc / Chọn nhiều), Voucher | Module 1 | Lê Phú | Vũ Giang Huy | `seed.js`, `voucherService.js`, API `/menu`, `/vouchers` | Hoàn thành |
| W2.2 | Cài đặt Engine Giỏ hàng tách dòng & Công thức tính tổng minh bạch | Module 2 | Vũ Giang Huy | Lê Phú | `CartManager` (Kotlin), `pricingService.js` | Hoàn thành |
| W2.3 | Xây dựng AhaMove/Lalamove Shipping Adapter & Bộ tính cước theo km | Module 2 & 4 | Lê Phú | Vũ Giang Huy | `shippingAdapter.js`, API `/shipping/quote`, `/call-shipper` | Hoàn thành |
| W3.1 | Giao diện Khách hàng: Thực đơn, BottomSheet tùy biến món, Giỏ hàng & Thanh toán | Module 2 | Vũ Giang Huy | Lê Phú | `CustomerHomeAndSheet.kt`, `CartCheckoutScreen.kt` | Hoàn thành |
| W3.2 | Giao diện Chủ quán/Bếp: Chuông báo đơn mới, Phiếu bếp nổi bật ghi chú, Từ chối & Hoàn tiền | Module 3 | Lê Phú | Vũ Giang Huy | `MerchantOrdersScreen.kt`, `NotificationHelper.kt` | Hoàn thành |
| W3.3 | Quản lý Trạng thái quán (Mở/Bận 15p–1d/Đóng) & Lịch thường ngày/tùy chỉnh | Module 3 | Lê Phú | Vũ Giang Huy | `storeScheduleService.js`, `MerchantMenuVoucherStatusScreen.kt` | Hoàn thành |
| W4.1 | Giao diện Khách hàng: Đồng bộ tài xế, Lộ trình 4 mốc + Rung, Đánh giá 1–5★ & Đặt lại đơn | Module 4 & 5 | Vũ Giang Huy | Lê Phú | `OrderTrackingAndHistoryScreen.kt`, `orderService.js` | Hoàn thành |
| W4.2 | Viết bộ Unit Test Backend (`node:test`) & Android JUnit Test | Kiểm thử | Lê Phú & Vũ Giang Huy | Cả nhóm | `businessRules.test.js` (6/6), `CartAndPricingTest.kt` (2/2) | Hoàn thành |
| W5.1 | Quay & kiểm duyệt 6 Video Demo từng chức năng (mỗi video ≤ 2 phút) | Nghiệm thu | Vũ Giang Huy | Lê Phú | `videos/01..06*.mp4`, `videos/DEMO_SCRIPTS.md` | Hoàn thành |
| W5.2 | Hoàn thiện Báo cáo cuối kỳ (Word/PDF), Slide bảo vệ (.pptx) & Bảng phân công | Tài liệu nộp | Vũ Giang Huy | Lê Phú | `Final_Report_*.docx/.pdf`, `Final_Presentation_*.pptx` | Hoàn thành |

---

## 3. Xác nhận của các thành viên

* **Lê Phú (`524H0121`):** Đã rà soát và xác nhận tỷ lệ đóng góp 50% – 50%.
* **Vũ Giang Huy (`524H0095`):** Đã rà soát và xác nhận tỷ lệ đóng góp 50% – 50%.
