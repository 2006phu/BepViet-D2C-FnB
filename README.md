# BếpViệt D2C — Nền tảng Đặt món & Điều phối Giao hàng Tự động (D2C F&B Platform)

**Đề tài cuối kỳ môn Phát triển ứng dụng di động — HK1/2026–2027**  
**Trường Đại học Tôn Đức Thắng (TDTU) — Khoa Công nghệ Thông tin**

## Thành viên nhóm
| MSSV | Họ và tên | Mảng phụ trách chính | Tỷ lệ đóng góp |
| :--- | :--- | :--- | :-: |
| `524H0121` | **Lê Phú** | Backend Node.js/SQLite/Socket.IO & Luồng Chủ quán/Bếp | **50%** |
| `524H0095` | **Vũ Giang Huy** | Luồng Khách hàng Android Compose, UML, Báo cáo & Video | **50%** |

---

## Danh mục 5 sản phẩm nộp bài
1. **Source code ứng dụng (`android-app/` & `backend/`):**
   - `android-app/`: Ứng dụng Android Native viết bằng **Kotlin + Jetpack Compose + Material 3**, hỗ trợ đầy đủ 2 vai trò **Khách hàng** và **Chủ quán / Bếp**.
   - `backend/`: Máy chủ **Node.js + Express + node:sqlite + Socket.IO** cùng Adapter tích hợp điều phối **AhaMove / Lalamove** (hỗ trợ chạy local tự chủ hoàn toàn).
2. **File báo cáo (Word & PDF):**
   - [Final_Report_D2C_FnB_Platform.docx](docs/Final_Report_D2C_FnB_Platform.docx)
   - [Final_Report_D2C_FnB_Platform.pdf](docs/Final_Report_D2C_FnB_Platform.pdf)
3. **File trình chiếu (PowerPoint):**
   - [Final_Presentation_D2C_FnB_Platform.pptx](docs/Final_Presentation_D2C_FnB_Platform.pptx)
4. **Bảng phân chia công việc nhóm:**
   - [Task_Division_Table.docx](docs/Task_Division_Table.docx) & [Task_Division_Table.md](docs/Task_Division_Table.md)
5. **Bộ 6 Videos Demo từng chức năng (mỗi video ≤ 2 phút):**
   - Thư mục `videos/` & kịch bản chi tiết tại [DEMO_SCRIPTS.md](videos/DEMO_SCRIPTS.md)

---

## Hướng dẫn chạy hệ thống Local

### 1. Khởi chạy Backend & Kiểm thử nghiệp vụ (`backend/`)
```powershell
cd backend
npm install
npm run seed
npm test       # Chạy bộ 6 Automated Tests (Cart tách dòng, Công thức hóa đơn, Voucher, Lịch quán, Shipping, Hoàn tiền)
npm start      # Chạy server tại http://localhost:3000
```

### 2. Build & Chạy Android App (`android-app/`)
- Mở thư mục `android-app/` bằng Android Studio (JDK 17/21, Android SDK 34) hoặc build qua CLI:
```powershell
# Trên Android Emulator, chuyển tiếp cổng 3000 về localhost máy tính:
adb reverse tcp:3000 tcp:3000
```
- **Lưu ý trên Windows nếu thư mục chứa dấu tiếng Việt:** Khi chạy unit test JUnit từ dòng lệnh, nên ánh xạ ổ đĩa tạm (`subst M: "<đường_dẫn_gốc>"`) để Gradle TestWorker nạp lớp kiểm thử ổn định:
```powershell
subst M: "D:\University\Phát triển ứng dụng di động\Cuối kì mobile"
cd M:\android-app
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```
- APK cài đặt sẵn nằm tại: `android-app/app/build/outputs/apk/debug/app-debug.apk`.
