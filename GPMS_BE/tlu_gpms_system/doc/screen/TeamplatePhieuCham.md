## IV. MẪU PHIẾU CHẤM: RUBRIC ĐÁNH GIÁ ĐỒ ÁN TỐT NGHIỆP DÀNH CHO CÁN BỘ HƯỚNG DẪN

> Mẫu dùng cho loại phiếu `ADVISOR` (Phiếu hướng dẫn). Phiếu chỉ gồm tiêu chí, trọng số, điểm tối đa và điểm đánh giá. Hệ thống **không có xếp mức** (Yếu / Trung bình / Khá / Giỏi / Xuất sắc) cho mọi loại phiếu.

### 1. Phần thông tin đầu phiếu

**RUBRIC ĐÁNH GIÁ ĐỒ ÁN TỐT NGHIỆP**
**DÀNH CHO CÁN BỘ HƯỚNG DẪN**

| Trường | Nội dung |
| :--- | :--- |
| Họ và tên cán bộ hướng dẫn | |
| Đơn vị công tác | |
| Họ và tên sinh viên | |
| Mã sinh viên | |
| Ngành học | |
| Lớp | |
| Tên đề tài | |
| Nhận xét | Nêu rõ ưu, nhược điểm và những nội dung cần chỉnh sửa trong đồ án, câu hỏi (nếu có). |

---

### 2. Bảng tiêu chí đánh giá

| Tiêu chí đánh giá | Trọng số | Điểm tối đa | Điểm đánh giá |
| :--- | :---: | :---: | :---: |
| **1. Chuyên cần, ý thức và thái độ** | **20%** | **2,0** | |
| 1.1. Tham gia đầy đủ các buổi hướng dẫn theo quy định | 10% | 1,0 | |
| 1.2. Nghiêm túc, tích cực tham gia trao đổi, thảo luận | 10% | 1,0 | |
| **2. Tiến độ thực hiện** | **30%** | **3,0** | |
| 2.1. Thực hiện các nội dung theo đúng đề cương và yêu cầu của giáo viên hướng dẫn | 15% | 1,5 | |
| 2.2. Nộp tiến độ đồ án đúng hạn | 15% | 1,5 | |
| **3. Đánh giá kết quả thực hiện** | **40%** | **4,0** | |
| 3.1. Hoàn thành và đảm bảo đầy đủ nội dung theo yêu cầu học phần Đồ án tốt nghiệp | 25% | 2,5 | |
| 3.2. Đảm bảo yêu cầu về hình thức trình bày, bản vẽ, tham khảo | 15% | 1,5 | |
| **4. Tính khoa học và ứng dụng thực tiễn** | **10%** | **1,0** | |
| 4.1. Tính mới, tính sáng tạo | 3% | 0,3 | |
| 4.2. Phạm vi và mức độ ứng dụng | 4% | 0,4 | |
| 4.3. Triển vọng của đề tài | 3% | 0,3 | |
| **TỔNG** | **100%** | **10** | |

---

### 3. Ánh xạ sang cấu trúc dữ liệu

| Trên phiếu giấy | Trong hệ thống |
| :--- | :--- |
| Tiêu chí lớn (1., 2., 3., 4.) | `EvaluationCriteriaGroup` |
| Tiêu chí nhỏ (1.1, 1.2...) | `EvaluationCriteria` |
| Trọng số | `EvaluationCriteria.weight` (trọng số nhóm = tổng tiêu chí con, không lưu) |
| Điểm tối đa | Tính ra: `weight × 10 / 100`, không lưu |
| Điểm đánh giá | `EvaluationDetail.score`, giảng viên nhập trên **thang 10** của từng tiêu chí (0–10, 1 chữ số thập phân), không nhập theo điểm tối đa. Phần đóng góp vào tổng = điểm × trọng số / 100 |
| Nhận xét | `EvaluationSheet` (nhận xét chung) |
| Họ tên, đơn vị cán bộ hướng dẫn; thông tin sinh viên, đề tài | Lấy từ dữ liệu giảng viên, sinh viên, đề tài; không nhập trên phiếu |
