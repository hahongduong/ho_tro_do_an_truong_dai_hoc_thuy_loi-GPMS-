<div align="center">

<img src="GPMS_FE/Frontend/Lecturer/src/assets/images/logo_dhtl.png" alt="TLU Logo" width="110" />

# 🎓 TLU GPMS — Graduation Project Management System

**Hệ thống hỗ trợ quản lý quy trình thực hiện đồ án tốt nghiệp**
*Khoa Công nghệ Thông tin — Trường Đại học Thủy lợi*

Số hóa trọn vẹn vòng đời đồ án: từ **đăng ký giáo viên hướng dẫn** → **đề cương** → **báo cáo & kiểm tra trùng lặp** → **hội đồng & lịch bảo vệ** → **chấm điểm theo rubric** → **thống kê giờ giảng**.

<br/>

![Java](https://img.shields.io/badge/Java_17-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot_3.3-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)
![Spring AI](https://img.shields.io/badge/Spring_AI-6DB33F?style=for-the-badge&logo=spring&logoColor=white)
![MySQL](https://img.shields.io/badge/MySQL_8.4-4479A1?style=for-the-badge&logo=mysql&logoColor=white)
<br/>
![React](https://img.shields.io/badge/React_19-20232A?style=for-the-badge&logo=react&logoColor=61DAFB)
![TypeScript](https://img.shields.io/badge/TypeScript-3178C6?style=for-the-badge&logo=typescript&logoColor=white)
![Vite](https://img.shields.io/badge/Vite-646CFF?style=for-the-badge&logo=vite&logoColor=white)
![Tailwind](https://img.shields.io/badge/Tailwind_CSS_4-06B6D4?style=for-the-badge&logo=tailwindcss&logoColor=white)
<br/>
![Docker](https://img.shields.io/badge/Docker-2496ED?style=for-the-badge&logo=docker&logoColor=white)
![Nginx](https://img.shields.io/badge/Nginx-009639?style=for-the-badge&logo=nginx&logoColor=white)
![Playwright](https://img.shields.io/badge/Playwright-2EAD33?style=for-the-badge&logo=playwright&logoColor=white)
![k6](https://img.shields.io/badge/k6-7D64FF?style=for-the-badge&logo=k6&logoColor=white)

🌐 **Cổng Sinh viên:** [sinhvien.quanlydoan.tech](https://sinhvien.quanlydoan.tech) &nbsp;•&nbsp; **Cổng Cán bộ:** [canbo.quanlydoan.tech](https://canbo.quanlydoan.tech) &nbsp;•&nbsp; **API:** `api.quanlydoan.tech`

</div>

---

## 📌 Mục lục

- [Bài toán](#-bài-toán)
- [Điểm nổi bật](#-điểm-nổi-bật)
- [Quy trình nghiệp vụ](#-quy-trình-nghiệp-vụ-5-giai-đoạn)
- [Vai trò & phân quyền](#-vai-trò--phân-quyền)
- [Kiến trúc hệ thống](#-kiến-trúc-hệ-thống)
- [Công nghệ](#-công-nghệ)
- [Cấu trúc thư mục](#-cấu-trúc-thư-mục)
- [Kiểm thử & chất lượng](#-kiểm-thử--chất-lượng)
- [Chạy dự án](#-chạy-dự-án)
- [Triển khai production](#-triển-khai-production)

---

## 🧩 Bài toán

Trước đây, việc quản lý đồ án tốt nghiệp ở Khoa được thực hiện rời rạc qua **email, Google Sheets và giấy tờ thủ công**: khó theo dõi tiến độ, dễ sai sót khi phân công, tốn công tổng hợp điểm và không minh bạch.

**TLU GPMS** gom toàn bộ quy trình về một nền tảng duy nhất, chuẩn hóa theo quy chế đào tạo (QĐ1305), tự động hóa các bước lặp lại và đảm bảo tính liêm chính học thuật — phục vụ **200–300 người dùng đồng thời** trong mùa cao điểm.

---

## ✨ Điểm nổi bật

| | Tính năng | Mô tả |
|:-:|---|---|
| 🤖 | **AI đọc báo cáo trùng lặp** | Trích xuất tỷ lệ trùng lặp & MSSV từ file PDF kết quả kiểm tra bằng **PDFBox + Regex**; nếu là bản scan/ảnh chụp thì tự động render trang và gọi **AI Vision (Spring AI)** để đọc. Đối chiếu nghiêm ngặt với số liệu giảng viên nhập (sai số < 0.01%) và MSSV của sinh viên trong CSDL. |
| ✅ | **Phê duyệt 2 cấp & cân bằng tải** | Giảng viên duyệt sơ bộ → Trưởng bộ môn xác nhận, điều phối lại để chia đều sinh viên, không vượt chỉ tiêu `max_students`, chỉ chốt khi 100% sinh viên đã có GVHD. |
| 📊 | **Chấm điểm theo Rubric động** | Cấu hình tiêu chí & trọng số phiếu chấm; tự tính điểm Hướng dẫn / Phản biện / Hội đồng / Tổng kết theo QĐ1305 – Điều 9.1, cảnh báo điểm lệch ≥ 1.5. |
| 🏛️ | **Hội đồng & lịch bảo vệ** | Lập hội đồng (Chủ tịch, Thư ký, 3 Ủy viên), gán sinh viên, phân công phản biện, đổi lịch, chấm & chỉnh sửa sau bảo vệ. |
| 🔔 | **Thông báo real‑time** | WebSocket (STOMP) đẩy thông báo tức thì theo sự kiện + gửi email (SMTP / SendGrid). |
| ⏰ | **Tự động hóa theo deadline** | 6 tác vụ `@Scheduled`: khóa giai đoạn quá hạn, tự chuyển `REJECTED`, đóng hội đồng, chuyển học kỳ, dọn token hết hạn… |
| 📥 | **Import Excel hàng loạt** | Nhập sinh viên/giảng viên/GVHD từ file `.xlsx` (Apache POI) với kiểm tra lỗi **từng ô**, phát hiện trùng lặp, ô gộp, sai tiêu đề, file giả mạo. |
| 🔐 | **Bảo mật nhiều lớp** | JWT (access + refresh) + **blacklist token** khi đăng xuất, **Google OAuth2**, RBAC theo vai trò & theo học kỳ, xác thực WebSocket handshake. |
| 📈 | **Thống kê giờ giảng** | Tổng hợp khối lượng hướng dẫn, nhận xét, phản biện, hội đồng của từng giảng viên. |
| 🕓 | **Timeline tiến độ** | Sinh viên theo dõi trạng thái đồ án qua dòng thời gian trực quan; giảng viên chấm tiến trình hàng tuần. |

---

## 🔄 Quy trình nghiệp vụ (5 giai đoạn)

```mermaid
flowchart LR
    A["🧑‍🎓 GĐ1<br/>Đăng ký GVHD<br/>& đề tài"] --> B["📝 GĐ2<br/>Đề cương<br/>+ GV nhận xét"]
    B --> C["⚙️ GĐ3<br/>Thực hiện đồ án<br/>+ phiếu theo dõi"]
    C --> D["📄 GĐ4<br/>Báo cáo<br/>+ check trùng lặp"]
    D --> E["🏛️ GĐ5<br/>Hội đồng, bảo vệ<br/>& chấm điểm"]
    E --> F["🏁 Điểm tổng kết<br/>& chỉnh sửa sau BV"]

    style A fill:#e0f2fe,stroke:#0284c7
    style B fill:#ede9fe,stroke:#7c3aed
    style C fill:#fef3c7,stroke:#d97706
    style D fill:#fee2e2,stroke:#dc2626
    style E fill:#dcfce7,stroke:#16a34a
    style F fill:#f1f5f9,stroke:#475569
```

<details>
<summary><b>Xem chi tiết từng giai đoạn</b></summary>

1. **Đăng ký GVHD** — Sinh viên đăng ký giảng viên + đề tài sơ bộ → Giảng viên duyệt cấp 1 → Trưởng bộ môn điều phối, gán GVHD cho sinh viên còn thiếu và công bố danh sách chính thức.
2. **Đề cương** — Trưởng bộ môn phân công GV nhận xét (khác GVHD) → Sinh viên nộp đề cương (nộp lại nhiều lần khi còn hạn) → GV nhận xét duyệt / yêu cầu chỉnh sửa → Hết hạn tự chuyển `REJECTED`.
3. **Thực hiện** — GVHD chấm điểm tiến trình hàng tuần và nộp phiếu theo dõi.
4. **Báo cáo** — Sinh viên nộp báo cáo → GVHD kiểm tra, tải lên kết quả kiểm tra trùng lặp (được AI xác minh) → Duyệt / yêu cầu chỉnh sửa.
5. **Bảo vệ** — Trưởng bộ môn lập hội đồng, gán sinh viên → Chủ tịch/Thư ký phân công 2 GV phản biện, đổi lịch → Chấm điểm theo rubric → Tính điểm tổng kết, sinh viên nộp bản chỉnh sửa sau bảo vệ.

</details>

---

## 👥 Vai trò & phân quyền

Hệ thống có **8 vai trò**. Một giảng viên có thể đồng thời giữ nhiều vai trò khác nhau trong cùng một học kỳ — quyền được cấp **động theo học kỳ và theo phân công**.

| Vai trò | Cổng | Trách nhiệm chính |
|---|---|---|
| 🧑‍🎓 Sinh viên | Sinh viên | Đăng ký GVHD, nộp đề cương/báo cáo, xem lịch & điểm |
| 🛠️ Admin | Cán bộ | Quản trị tài khoản, khoa/ngành, học kỳ, mốc thời gian |
| 🏢 Trưởng bộ môn | Cán bộ | Điều phối toàn bộ quy trình, lập hội đồng, thống kê |
| 👨‍🏫 GV hướng dẫn | Cán bộ | Duyệt đăng ký, chấm tiến trình, kiểm tra báo cáo |
| 🔍 GV nhận xét | Cán bộ | Đánh giá đề cương |
| ⚖️ GV phản biện | Cán bộ | Phản biện đồ án |
| 👑 Chủ tịch HĐ | Cán bộ | Điều phối buổi bảo vệ, phân công phản biện |
| ✍️ Thư ký HĐ | Cán bộ | Ghi biên bản, đổi lịch, hỗ trợ hội đồng |

---

## 🏗️ Kiến trúc hệ thống

```mermaid
flowchart TB
    subgraph Client["🌐 Trình duyệt"]
        SV["Cổng Sinh viên<br/>React 19 + Vite"]
        CB["Cổng Cán bộ<br/>React 19 + Vite"]
    end

    subgraph VPS["☁️ VPS — Docker network"]
        NGX["Nginx Reverse Proxy<br/>HTTPS / SSL"]
        BE["Spring Boot API<br/>REST + WebSocket STOMP"]
        DB[("MySQL 8.4")]
        SCH["@Scheduled Jobs"]
    end

    subgraph Ext["🔌 Dịch vụ ngoài"]
        CLD["Cloudinary<br/>Lưu trữ file"]
        AI["AI Vision<br/>Spring AI"]
        GG["Google OAuth2"]
        MAIL["SMTP / SendGrid"]
    end

    SV & CB -->|HTTPS| NGX
    NGX --> BE
    BE --> DB
    SCH --> BE
    BE --> CLD & AI & GG & MAIL
```

**Backend** áp dụng kiến trúc **Modular Monolith** — mỗi nghiệp vụ là một *feature module* độc lập với cấu trúc nhất quán:

```
features/<module>/
├── controller/     # REST endpoints
├── dto/            # request / response (validation)
├── entity/         # JPA entities
├── mapper/         # MapStruct
├── repository/     # Spring Data JPA
└── service/        # interface + impl + helper
```

15 module: `account` · `registration` · `advisor` · `outline` · `report` · `defense` · `grade_capstone` · `score_config` · `deadline` · `semester` · `faculty` · `notification` · `statistic` · `timeline` · `teamplate` …

**Frontend** tách thành **2 ứng dụng SPA** (Sinh viên & Cán bộ) theo cấu trúc *feature‑based*, dùng React Query cho server state, Zustand cho client state, React Hook Form + Zod cho form/validation.

---

## 🛠️ Công nghệ

<table>
<tr><th>Tầng</th><th>Công nghệ</th></tr>
<tr><td><b>Backend</b></td><td>Java 17, Spring Boot 3.3, Spring Security (OAuth2 Resource Server / JWT), Spring Data JPA, Spring WebSocket, Spring AI, OpenFeign, MapStruct, Lombok, Apache PDFBox, Apache POI</td></tr>
<tr><td><b>Frontend</b></td><td>React 19, TypeScript, Vite, Tailwind CSS 4, TanStack React Query, Zustand, React Router 7, React Hook Form, Zod, STOMP.js, Axios</td></tr>
<tr><td><b>Database</b></td><td>MySQL 8.4</td></tr>
<tr><td><b>Lưu trữ & tích hợp</b></td><td>Cloudinary, Google OAuth2, SMTP / SendGrid, AI Vision model (OpenAI‑compatible API)</td></tr>
<tr><td><b>Kiểm thử</b></td><td>JUnit + Spring Boot Test, Vitest + Testing Library, Playwright (E2E), k6 (load test)</td></tr>
<tr><td><b>DevOps</b></td><td>Docker, Docker Compose, Nginx reverse proxy + SSL, Docker Hub, VPS</td></tr>
</table>

---

## 📁 Cấu trúc thư mục

```
GPMS/
├── GPMS_BE/tlu_gpms_system/          # ☕ Backend Spring Boot
│   ├── src/main/java/.../
│   │   ├── common/                   # utils: excel, pdf_scanner, mail, cloudinary
│   │   ├── configuration/            # security, websocket, schedule, ai_model, exception
│   │   └── features/                 # 15 module nghiệp vụ
│   ├── src/test/                     # unit & integration test
│   ├── deployment/                   # infra / services / proxy (Docker Compose + Nginx)
│   ├── doc/                          # đặc tả nghiệp vụ, sequence & class diagram, bug log, test data
│   └── Dockerfile
│
└── GPMS_FE/Frontend/
    ├── Student/                      # ⚛️ Cổng Sinh viên  (port 5174)
    ├── Lecturer/                     # ⚛️ Cổng Cán bộ     (port 5173)
    └── e2e/                          # 🎭 Playwright + k6
```

---

## 🧪 Kiểm thử & chất lượng

Dự án được đầu tư kiểm thử ở **nhiều tầng**:

| Tầng | Công cụ | Phạm vi |
|---|---|---|
| Unit / Integration (BE) | JUnit, Spring Boot Test | ~95 lớp test cho service & nghiệp vụ |
| Component (FE) | Vitest, Testing Library | ~100 file test cho 2 cổng |
| E2E Integration | Playwright | 12 nhóm nghiệp vụ: account, registration, outline, defense, grade… |
| Bảo mật (NFR) | Playwright | Stored XSS, API hardening, session token, quyền truy cập file |
| Hiệu năng (NFR) | Playwright, **k6** | Thời gian tải trang, upload báo cáo, tải đọc dữ liệu đồng thời |

Ngoài ra, thư mục `doc/` lưu lại **đặc tả nghiệp vụ, sequence/class diagram, nhật ký bug (nguyên nhân – cách sửa)** và **bộ dữ liệu kiểm thử** (hàng chục file Excel/PDF cho các ca biên: sai định dạng, ô gộp, file rỗng, MSSV sai…) — giúp quy trình phát triển có thể truy vết và tái lập.

---

## 🚀 Chạy dự án

### Yêu cầu

- JDK 17+, Maven (đã kèm `mvnw`)
- Node.js 20+
- MySQL 8.x (hoặc Docker)

### 1️⃣ Backend

```bash
cd GPMS_BE/tlu_gpms_system
# Khai báo biến môi trường (xem bảng bên dưới), sau đó:
./mvnw spring-boot:run -Dspring-boot.run.profiles=prod
```

<details>
<summary><b>Biến môi trường cần thiết</b></summary>

| Nhóm | Biến |
|---|---|
| Database | `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` |
| JWT | `JWT_SIGN_KEY`, `JWT_TIME_EXPIRATION`, `JWT_TIME_REFRESH` |
| Google OAuth | `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` |
| Cloudinary | `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET` |
| AI | `AI_API_KEY`, `AI_BASE_URL`, `AI_MODEL` |
| Mail | `MAIL_ENABLED`, `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `SENDGRID_API_KEY`, `SENDGRID_FROM` |
| Ứng dụng | `APP_ALLOWED_ORIGINS`, `APP_COOKIE_SECURE`, `APP_STUDENT_LOGIN_URL`, `MAX_FILE_SIZE` |

</details>

### 2️⃣ Frontend

```bash
# Cổng Cán bộ — http://localhost:5173
cd GPMS_FE/Frontend/Lecturer
cp .env.example .env      # VITE_API_BASE_URL, VITE_GOOGLE_CLIENT_ID, VITE_GOOGLE_REDIRECT_URI
npm install && npm run dev

# Cổng Sinh viên — http://localhost:5174
cd GPMS_FE/Frontend/Student
cp .env.example .env
npm install && npm run dev
```

### 3️⃣ Kiểm thử

```bash
# Backend
./mvnw test

# Frontend
npm run test

# E2E
cd GPMS_FE/Frontend/e2e && npx playwright test
```

---

## ☁️ Triển khai production

Hệ thống được đóng gói bằng **Docker** và triển khai trên VPS theo 3 lớp Compose tách biệt:

```
deployment/
├── infra/      → MySQL 8.4 (chạy một lần, dữ liệu bền vững)
├── services/   → Backend + 2 Frontend (image trên Docker Hub, cập nhật bằng pull/up)
└── proxy/      → Nginx reverse proxy + SSL, định tuyến theo subdomain
```

- Không container nào mở cổng trực tiếp ra Internet — mọi request đi qua **Nginx (HTTPS)**.
- Định tuyến theo subdomain: `sinhvien.*` → Cổng SV, `canbo.*` → Cổng Cán bộ, `api.*` → Backend.
- Múi giờ container đặt `Asia/Ho_Chi_Minh` để các job `@Scheduled` chạy đúng giờ Việt Nam.

---

<div align="center">

**Made with ☕ & ❤️ at Thuyloi University**

</div>
