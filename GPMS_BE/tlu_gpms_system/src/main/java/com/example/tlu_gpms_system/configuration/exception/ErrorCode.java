package com.example.tlu_gpms_system.configuration.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public enum ErrorCode {
        // COMMON
        SYSTEM_ERROR(1001, "Hệ thống không phản hồi", HttpStatus.INTERNAL_SERVER_ERROR),
        SERVICE_UNAVAILABLE(1002, "Hệ thống không hỗ trợ", HttpStatus.SERVICE_UNAVAILABLE),
        VALIDATION_FAIL(1003, "Xác thực thất bại", HttpStatus.UNPROCESSABLE_ENTITY),
        RESOURCE_ALREADY_EXISTS(1004, "Thông tin đã tồn tại", HttpStatus.CONFLICT),
        RESOURCE_NOT_FOUND(1005, "Thông tin không có sẵn", HttpStatus.NOT_FOUND),
        INVALID_REQUEST(1006, "Yêu cầu không hợp lệ", HttpStatus.BAD_REQUEST),
        OPERATION_NOT_ALLOWED(1007, "Hệ thống không cấp phép", HttpStatus.METHOD_NOT_ALLOWED),
        INVALID_SORT_FIELD(1008, "Trường sắp xếp không hợp lệ", HttpStatus.BAD_REQUEST),

        // SECURITY
        UNAUTHORIZED(2000, "Phiên đăng nhập của bạn đã hết hạn", HttpStatus.UNAUTHORIZED),
        TOKEN_INVALID(2000, "Vui lòng xác minh danh tính", HttpStatus.UNAUTHORIZED),
        FORBIDDEN(2001, "Bạn không có quyền truy cập (access denied)", HttpStatus.FORBIDDEN),
        TOKEN_EXPIRED(2002, "Token đã hết hạn", HttpStatus.UNAUTHORIZED),
        INVALID_TOKEN(2003, "Token không đúng định dạng. Đăng nhập lại", HttpStatus.UNAUTHORIZED),
        // Đăng nhập Google OAuth2
        INVALID_REDIRECT_URI(2008, "Địa chỉ chuyển hướng đăng nhập không hợp lệ", HttpStatus.BAD_REQUEST),
        GOOGLE_LOGIN_FAILED(2009, "Đăng nhập Google thất bại, vui lòng thử lại", HttpStatus.BAD_REQUEST),

        // ROLE_PERMISSION
        PERMISSION_EXIST(2004, "Permession đã tồn tại", HttpStatus.BAD_REQUEST),
        PERMISSION_NOT_EXIST(2005, "Permession không tồn tại", HttpStatus.NOT_FOUND),
        ROLE_EXIST(2006, "Role đã tồn tại", HttpStatus.BAD_REQUEST),
        ROLE_NOT_EXIST(2007, "Role không tồn tại", HttpStatus.NOT_FOUND),

        // API THIRD
        // MAIL SERVICE
        MAIL_SERVICE_FAIL(4000, "Không gửi được mail", HttpStatus.BAD_REQUEST),

        // CLOUDINARY_SERVICE
        CLOUDINARY_SERVICE_FAIL(4000, "Lưu thất bại", HttpStatus.BAD_REQUEST),

        // AI SERVICE
        AI_SERVICE_TIMEOUT(4000, "Mạng rớt & AI timeout. Hãy thử lại", HttpStatus.BAD_REQUEST),

        // FIELD VALIDATION
        // ACCOUNT
        USER_NOT_FOUND(4000, "Tài khoản của bạn không tồn tại", HttpStatus.NOT_FOUND),
        ACCOUNT_INVALID(4000, "Tài khoản của bạn không được cấp phép hệ thống", HttpStatus.BAD_REQUEST),
        EMAIL_EMPTY(4000, "Email không được để trống", HttpStatus.BAD_REQUEST),
        EMAIL_INVALID(4000, "Email không đúng định dạng", HttpStatus.BAD_REQUEST),
        FIRST_NAME_EMPTY(4000, "Họ không được để trống", HttpStatus.BAD_REQUEST),
        CODE_EMPTY(4000, "Mã định danh google gửi không được để trống", HttpStatus.BAD_REQUEST),
        PHONE_EMPTY(4000, "Số điện thoại không được để trống", HttpStatus.BAD_REQUEST),
        LAST_NAME_EMPTY(4000, "Tên không được để trống", HttpStatus.BAD_REQUEST),
        STUDENT_CODE_EMPTY(4000, "Mã sinh viên không được để trống", HttpStatus.BAD_REQUEST),
        BATCH_EMPTY(4000, "Khóa học không được để trống", HttpStatus.BAD_REQUEST),
        CLASS_NAME_EMPTY(4000, "Tên lớp không được để trống", HttpStatus.BAD_REQUEST),
        MAJOR_ID_NULL(4000, "Ngành học không được để trống", HttpStatus.BAD_REQUEST),
        ORGANIZATION_EMPTY(4000, "Đơn vị công tác không được để trống", HttpStatus.BAD_REQUEST),
        AMOUNT_NULL(4000, "Số lượng sinh viên hướng dẫn không được để trống", HttpStatus.BAD_REQUEST),
        AMOUNT_INVALID(4000, "Số lượng sinh viên hướng dẫn phải là số nguyên không âm", HttpStatus.BAD_REQUEST),
        ACADEMIC_TITLE_EMPTY(4000, "Vui lòng chọn học hàm / học vị", HttpStatus.BAD_REQUEST),
        ACADEMIC_TITLE_INVALID(4000, "Học hàm, học vị không hợp lệ", HttpStatus.BAD_REQUEST),

        // BUSINESS LOGIC
        EMAIL_EXIST(3001, "Email đã tồn tại trong hệ thống", HttpStatus.CONFLICT),
        STUDENT_CODE_EXIST(3002, "Mã sinh viên đã tồn tại trong hệ thống", HttpStatus.CONFLICT),
        MAJOR_NOT_FOUND(3003, "Ngành học không tồn tại", HttpStatus.NOT_FOUND),

        // STUDENT IMPORT - FILE
        FILE_EMPTY(4000, "File import không được để trống", HttpStatus.BAD_REQUEST),
        FILE_INVALID_FORMAT(4000, "File import phải có định dạng .xlsx", HttpStatus.BAD_REQUEST),
        FILE_HEADER_INVALID(4000, "Dòng tiêu đề không đúng với file mẫu", HttpStatus.BAD_REQUEST),
        FILE_MERGED_CELLS(4000, "File import không được chứa ô bị gộp", HttpStatus.BAD_REQUEST),
        FILE_NO_DATA(4000, "File import không có dòng dữ liệu nào", HttpStatus.BAD_REQUEST),
        FILE_TOO_LARGE(4000, "File import vượt quá dung lượng cho phép (50MB)", HttpStatus.BAD_REQUEST),
        FILE_EXPORT_FAIL(4000, "Không tạo được file Excel, vui lòng thử lại", HttpStatus.INTERNAL_SERVER_ERROR),

        // STUDENT IMPORT - ROW (dùng chung cho import Excel và nhập thủ công)
        STUDENT_CODE_INVALID(4000, "Mã sinh viên phải gồm đúng 10 chữ số", HttpStatus.BAD_REQUEST),
        STUDENT_CODE_DUPLICATED_IN_FILE(4000, "Mã sinh viên bị trùng với dòng khác trong file", HttpStatus.BAD_REQUEST),
        TEACHER_CODE_DUPLICATED_IN_FILE(4000, "Mã giảng viên bị trùng với dòng khác trong file", HttpStatus.BAD_REQUEST),
        FIRST_NAME_INVALID(4000, "Họ không được chứa số và kí tự đặc biệt", HttpStatus.BAD_REQUEST),
        LAST_NAME_INVALID(4000, "Tên chỉ được chứa chữ cái", HttpStatus.BAD_REQUEST),
        EMAIL_DUPLICATED_IN_FILE(4000, "Email bị trùng với dòng khác trong file", HttpStatus.BAD_REQUEST),
        PHONE_INVALID(4000, "Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0", HttpStatus.BAD_REQUEST),
        // Dùng chung cho import sinh viên và giáo viên
        PHONE_DUPLICATED_IN_FILE(4000, "Số điện thoại bị trùng với dòng khác trong file", HttpStatus.BAD_REQUEST),
        BATCH_INVALID(4000, "Khóa học không đúng định dạng (VD: K64)", HttpStatus.BAD_REQUEST),
        CLASS_NAME_INVALID(4000, "Tên lớp không được chứa ký tự đặc biệt", HttpStatus.BAD_REQUEST),
        MAJOR_EMPTY(4000, "Ngành học không được để trống", HttpStatus.BAD_REQUEST),
        MAJOR_INVALID(4000, "Ngành học không tồn tại trong hệ thống", HttpStatus.BAD_REQUEST),
        STUDENT_EMAIL_DOMAIN_INVALID(4000, "Email sinh viên phải có đuôi @gmail.com", HttpStatus.BAD_REQUEST),
        // Dòng sai từ 2 trường trở lên (sinh viên và giáo viên). Message thực tế liệt
        // kê các trường sai,
        // VD "Tên và Số điện thoại không hợp lệ, vui lòng kiểm tra lại"; message dưới
        // đây chỉ là mặc định
        ROW_INFO_INVALID(4000, "Thông tin nhập không hợp lệ, vui lòng kiểm tra lại", HttpStatus.BAD_REQUEST),

        // STUDENT IMPORT - DATABASE
        // Cảnh báo vàng: không phải lỗi, trả HTTP 200 kèm code riêng
        // Sinh viên đã có và nhập lại (form hoặc Excel) y hệt thông tin cũ
        STUDENT_NO_CHANGE(1101, "Sinh viên đã có trong học kỳ, thông tin không thay đổi", HttpStatus.OK),
        // Nhập lại sinh viên đã hoàn thành đồ án (COMPLETED) trong chính học kỳ đang
        // chọn
        STUDENT_THESIS_COMPLETED_IN_SEMESTER(1102, "Sinh viên đã hoàn thành đồ án trong học kỳ này", HttpStatus.OK),

        // STUDENT IMPORT - HỌC KỲ (sinh viên tham gia đồ án theo học kỳ qua
        // thesis_topic)
        SEMESTER_REQUIRED(3022, "Vui lòng chọn học kỳ", HttpStatus.BAD_REQUEST),
        SEMESTER_ALREADY_COMPLETED(3023, "Học kỳ đã kết thúc, không thể thêm sinh viên", HttpStatus.CONFLICT),
        STUDENT_THESIS_ALREADY_COMPLETED(3024,
                        "Sinh viên đã hoàn thành đồ án ở học kỳ trước, không thể thêm vào học kỳ mới",
                        HttpStatus.CONFLICT),
        STUDENT_THESIS_IN_OTHER_SEMESTER(3025, "Sinh viên đang làm đồ án ở học kỳ khác", HttpStatus.CONFLICT),
        // Bộ lọc trạng thái trên danh sách sinh viên không phải ThesisStage hay
        // DISQUALIFIED/CANCELLED
        STUDENT_STATUS_FILTER_INVALID(3026, "Trạng thái lọc không hợp lệ", HttpStatus.BAD_REQUEST),

        // STUDENT UPDATE / DELETE
        // Cảnh báo vàng: sửa sinh viên nhưng gửi lên y hệt thông tin cũ
        STUDENT_UPDATE_NO_CHANGE(1103, "Thông tin sinh viên không thay đổi", HttpStatus.OK),
        // Cảnh báo vàng: giáo viên tự sửa thông tin (PUT /teacher/my-info) nhưng gửi lên y hệt thông tin cũ
        TEACHER_UPDATE_NO_CHANGE(1104, "Thông tin giảng viên không thay đổi", HttpStatus.OK),
        STUDENT_NOT_IN_SEMESTER(3027, "Sinh viên không có trong học kỳ này", HttpStatus.NOT_FOUND),
        // Chỉ xóa được sinh viên chưa gửi đơn đăng ký GVHD, chưa được phân công GVHD và
        // chưa có tên đề tài
        STUDENT_CANNOT_BE_DELETED(3028, "Sinh viên đã đăng ký giáo viên hướng dẫn hoặc đề tài, không thể xóa",
                        HttpStatus.CONFLICT),
        SEMESTER_COMPLETED_CANNOT_DELETE(3029, "Học kỳ đã kết thúc, không thể xóa sinh viên", HttpStatus.CONFLICT),
        // Import / nhập thủ công sinh viên luôn vào học kỳ hiện tại, chưa có kỳ nào
        // đang diễn ra thì chặn
        CURRENT_SEMESTER_NOT_FOUND(3030, "Hiện chưa có học kỳ nào đang diễn ra, không thể thêm sinh viên",
                        HttpStatus.CONFLICT),
        // Sửa / xóa sinh viên thuộc ngành mà Trưởng ngành không phụ trách (vẫn xem được
        // trên danh sách)
        STUDENT_NOT_IN_MAJOR_SCOPE(3032, "Bạn không có quyền thao tác với sinh viên không thuộc ngành phụ trách",
                        HttpStatus.FORBIDDEN),
        // Admin đổi ngành khi sinh viên đang làm đồ án (có đề tài OFFICIAL /
        // IN_PROGRESS ở bất kỳ học kỳ nào)
        STUDENT_THESIS_IN_PROGRESS_CANNOT_CHANGE_MAJOR(3033, "Sinh viên đang làm đồ án, không thể đổi ngành",
                        HttpStatus.CONFLICT),

        // STUDENT DETAIL
        STUDENT_NOT_FOUND(3008, "Sinh viên không tồn tại", HttpStatus.NOT_FOUND),

        // TEACHER IMPORT - ROW (dùng chung cho import Excel và nhập thủ công)
        ORGANIZATION_INVALID(4000,
                        "Đơn vị công tác chỉ gồm chữ, số, khoảng trắng và các dấu . , - & ( ) ' / (tối đa 255 ký tự)",
                        HttpStatus.BAD_REQUEST),
        TEACHER_EMAIL_DOMAIN_INVALID(4000,
                        "Email giáo viên phải có đuôi @tlu.edu.vn (trong trường) hoặc @gmail.com (ngoài trường)",
                        HttpStatus.BAD_REQUEST),
        ORGANIZATION_NOT_MATCH_EMAIL(4000,
                        "Đơn vị công tác không khớp với email (email @tlu.edu.vn phải là Trường Đại học Thủy lợi, email @gmail.com phải là trường khác)",
                        HttpStatus.BAD_REQUEST),
        MAJOR_NOT_ALLOWED(4000, "Giáo viên ngoài trường không được điền ngành", HttpStatus.BAD_REQUEST),

        // TEACHER IMPORT - DATABASE
        // Cảnh báo vàng: không phải lỗi, trả HTTP 200 kèm code riêng. Dùng chung cho cả
        // 3 cách thêm giáo viên
        TEACHER_ALREADY_ACTIVE(1100, "Giáo viên đã có trong hệ thống, thông tin không thay đổi", HttpStatus.OK),

        // TEACHER ACTIVATE (cách 3: kích hoạt từ danh sách)
        TEACHER_NOT_FOUND(4042, "Không tìm thấy thông tin giảng viên", HttpStatus.NOT_FOUND),
        TEACHER_CODE_EMPTY(4000, "Mã giảng viên không được để trống", HttpStatus.BAD_REQUEST),
        TEACHER_CODE_EXIST(3015, "Mã giảng viên đã tồn tại trong hệ thống", HttpStatus.CONFLICT),
        TEACHER_CODE_INVALID(4000, "Mã giảng viên không hợp lệ", HttpStatus.BAD_REQUEST),
        TEACHER_HAS_ASSIGNED_STUDENTS(3016, "Không thể xóa giảng viên đang có sinh viên hướng dẫn hoặc dữ liệu đồ án liên quan", HttpStatus.CONFLICT),

        // TEACHER UPDATE AMOUNT: chỉ sửa được giáo viên đang hoạt động
        TEACHER_INACTIVE(3012, "Giáo viên không hoạt động trong kì này, không thể cập nhật số lượng hướng dẫn",
                        HttpStatus.CONFLICT),

        // IMPORT SINH VIÊN / GIÁO VIÊN - DATABASE: mã SV / email / SĐT trùng với tài
        // khoản đã có.
        // Message thực tế liệt kê các trường bị trùng, VD "Mã sinh viên, Email trùng
        // với tài khoản đã tồn tại trong hệ thống"
        ACCOUNT_DUPLICATED(3014, "Thông tin trùng với tài khoản đã tồn tại trong hệ thống", HttpStatus.CONFLICT),

        // SEMESTER
        SEMESTER_START_DATE_NULL(4000, "Ngày bắt đầu không được để trống", HttpStatus.BAD_REQUEST),
        SEMESTER_END_DATE_NULL(4000, "Ngày kết thúc không được để trống", HttpStatus.BAD_REQUEST),
        SEMESTER_NOT_FOUND(4041, "Không tìm thấy học kỳ yêu cầu", HttpStatus.NOT_FOUND),
        SEMESTER_NAME_EXIST(3005, "Tên học kỳ đã tồn tại trong hệ thống", HttpStatus.CONFLICT),
        INVALID_SEMESTER_DATES(3006, "Ngày bắt đầu phải đứng trước ngày kết thúc", HttpStatus.BAD_REQUEST),
        SEMESTER_DATE_OVERLAP(3020, "Khoảng thời gian học kỳ bị trùng lặp với học kỳ khác", HttpStatus.CONFLICT),
        SEMESTER_CONFIG_INVALID(4000, "Cấu hình khung thời gian học kỳ không hợp lệ", HttpStatus.BAD_REQUEST),

        // SEMESTER ADVISOR
        TEACHER_LIST_EMPTY(4001, "Danh sách giáo viên không được để trống", HttpStatus.BAD_REQUEST),
        FILE_EXCEL_EMPTY(4002, "File Excel tải lên không có dữ liệu", HttpStatus.BAD_REQUEST),
        SEMESTER_NOT_EDITABLE(4003, "Chỉ có thể phân công giáo viên hướng dẫn cho học kỳ đang diễn ra",
                        HttpStatus.BAD_REQUEST),
        TEACHER_ACCOUNT_INACTIVE(4004, "Tài khoản giảng viên đang bị khóa hoặc ngưng hoạt động",
                        HttpStatus.BAD_REQUEST),
        SEMESTER_COMPLETED_QUOTA_NOT_EDITABLE(3192, "Học kỳ đã kết thúc, không thể thay đổi hạn mức hướng dẫn",
                        HttpStatus.CONFLICT),
        INVALID_EXCEL_FORMAT(4005, "Định dạng file tải lên không hợp lệ, yêu cầu file .xlsx", HttpStatus.BAD_REQUEST),
        ADVISOR_NOT_FOUND(4006, "Giảng viên chưa được phân công làm giáo viên hướng dẫn trong kỳ này",
                        HttpStatus.NOT_FOUND),
        ADVISOR_HAS_STUDENTS(4007,
                        "Không thể loại bỏ giảng viên khỏi học kỳ vì đã có sinh viên đăng ký hoặc phân công hướng dẫn",
                        HttpStatus.BAD_REQUEST),

        // FACULTY & MAJOR FIELD VALIDATION
        FACULTY_CODE_EMPTY(4000, "Mã khoa không được để trống", HttpStatus.BAD_REQUEST),
        FACULTY_NAME_EMPTY(4000, "Tên khoa không được để trống", HttpStatus.BAD_REQUEST),
        FACULTY_STATUS_NULL(4000, "Trạng thái khoa không được để trống", HttpStatus.BAD_REQUEST),
        MAJOR_NAME_EMPTY(4000, "Tên ngành không được để trống", HttpStatus.BAD_REQUEST),
        MAJOR_STATUS_NULL(4000, "Trạng thái ngành không được để trống", HttpStatus.BAD_REQUEST),
        MAJOR_HEAD_ACCOUNT_NULL(4000, "Tài khoản Trưởng ngành không được để trống", HttpStatus.BAD_REQUEST),
        // FACULTY & MAJOR BUSINESS LOGIC
        FACULTY_NOT_FOUND(3008, "Khoa không tồn tại", HttpStatus.NOT_FOUND),
        FACULTY_CODE_EXIST(3009, "Mã khoa đã tồn tại trong hệ thống", HttpStatus.CONFLICT),
        FACULTY_NAME_EXIST(3010, "Tên khoa đã tồn tại trong hệ thống", HttpStatus.CONFLICT),
        MAJOR_NAME_EXIST_IN_FACULTY(3011, "Tên ngành đã tồn tại trong cùng một khoa", HttpStatus.CONFLICT),
        FACULTY_CANNOT_BE_DEACTIVATED(3012,
                        "Không thể vô hiệu hóa khoa nếu vẫn còn ngành hoặc sinh viên/giảng viên đang hoạt động trong khoa đó",
                        HttpStatus.BAD_REQUEST),
        FACULTY_CANNOT_BE_DELETED(3013,
                        "Không thể xóa khoa nếu vẫn còn ngành hoặc sinh viên/giảng viên đang hoạt động trong khoa đó",
                        HttpStatus.BAD_REQUEST),
        MAJOR_CANNOT_BE_DELETED(3014, "Không thể xóa ngành vì vẫn còn sinh viên hoặc giảng viên thuộc ngành này",
                        HttpStatus.BAD_REQUEST),
        // TRƯỞNG NGÀNH & PHẠM VI NGÀNH
        HEAD_OF_MAJOR_NOT_FOUND(3015, "Tài khoản được chọn làm Trưởng ngành không tồn tại", HttpStatus.NOT_FOUND),
        ACCOUNT_NOT_ELIGIBLE_HEAD_OF_MAJOR(3016,
                        "Trưởng ngành phải là giáo viên trong trường thuộc ngành này và tài khoản đang hoạt động",
                        HttpStatus.BAD_REQUEST),
        ACCOUNT_ALREADY_HEAD_OF_OTHER_MAJOR(3017, "Tài khoản này đang là Trưởng ngành của ngành khác",
                        HttpStatus.CONFLICT),
        MAJOR_NOT_IN_SCOPE(3018, "Bạn không có quyền thao tác trên ngành này", HttpStatus.FORBIDDEN),
        TEACHER_MANAGED_BY_OTHER_MAJOR(3019, "Giáo viên thuộc ngành khác, bạn không có quyền cập nhật",
                        HttpStatus.FORBIDDEN),
        MAJOR_CODE_EXIST(3021, "Mã ngành đã tồn tại trong hệ thống", HttpStatus.CONFLICT),

        // ADVISOR ASSIGNMENT
        REGISTRATION_NOT_FOUND(3022, "Không tìm thấy đơn đăng ký giáo viên hướng dẫn", HttpStatus.NOT_FOUND),
        REGISTRATION_STATUS_INVALID(4000, "Trạng thái đơn đăng ký không hợp lệ để thực hiện thao tác này",
                        HttpStatus.BAD_REQUEST),
        ASSIGNMENT_ALREADY_LOCKED(4000, "Danh sách phân công GVHD đã bị khóa, không thể chỉnh sửa",
                        HttpStatus.BAD_REQUEST),
        ADVISOR_QUOTA_EXCEEDED(4000, "Vượt quá chỉ tiêu hướng dẫn tối đa của giảng viên trong học kỳ",
                        HttpStatus.BAD_REQUEST),
        CO_SUPERVISOR_SAME_AS_MAIN(4000, "Giảng viên hướng dẫn 2 không được trùng với giảng viên hướng dẫn chính",
                        HttpStatus.BAD_REQUEST),
        REGISTRATION_LIST_EMPTY(4000, "Danh sách đơn đăng ký không được để trống", HttpStatus.BAD_REQUEST),
        STUDENT_LIST_EMPTY(4000, "Danh sách sinh viên không được để trống", HttpStatus.BAD_REQUEST),
        TEACHER_NOT_ASSIGNED_IN_SEMESTER(4000, "Giảng viên chưa được phân công làm GVHD trong học kỳ này",
                        HttpStatus.BAD_REQUEST),
        ADVISOR_REGISTRATION_PERIOD_ACTIVE(4000,
                        "Thời hạn đăng ký GVHD của sinh viên chưa kết thúc, không thể thực hiện thao tác này",
                        HttpStatus.BAD_REQUEST),
        PENDING_REGISTRATIONS_REMAIN(4000,
                        "Vẫn còn đơn đăng ký chưa được xử lý (trạng thái chờ duyệt), không thể chốt danh sách",
                        HttpStatus.BAD_REQUEST),
        UNASSIGNED_STUDENTS_REMAIN(4000, "Vẫn còn sinh viên chưa có giảng viên hướng dẫn, không thể chốt danh sách",
                        HttpStatus.BAD_REQUEST),
        CO_SUPERVISOR_REQUIRES_MAIN_SUPERVISOR(4000,
                        "Sinh viên phải có giảng viên hướng dẫn chính trước khi phân công giảng viên phụ",
                        HttpStatus.BAD_REQUEST),

        // ADVISOR REGISTRATION
        MULTIPLE_ONGOING_SEMESTERS(
                        3034,
                        "Có nhiều hơn một học kỳ đang diễn ra",
                        HttpStatus.CONFLICT),

        ADVISOR_REGISTRATION_DEADLINE_NOT_FOUND(
                        3035,
                        "Chưa cấu hình thời hạn đăng ký GVHD cho học kỳ này",
                        HttpStatus.NOT_FOUND),

        ADVISOR_REGISTRATION_DEADLINE_CLOSED(
                        3036,
                        "Đợt đăng ký GVHD chưa mở hoặc đã hết hạn",
                        HttpStatus.FORBIDDEN),

        MULTIPLE_ADVISOR_REGISTRATION_DEADLINES(
                        3037,
                        "Có nhiều Deadline đăng ký GVHD đang mở trong học kỳ này",
                        HttpStatus.CONFLICT),

        ADVISOR_REGISTRATION_NOT_PENDING(
                        3038,
                        "Chỉ được cập nhật đơn khi trạng thái là Chờ duyệt",
                        HttpStatus.CONFLICT),

        ADVISOR_QUOTA_NOT_CONFIGURED(
                        3039,
                        "Quota hướng dẫn của giảng viên chưa được cấu hình hợp lệ",
                        HttpStatus.CONFLICT),

        ADVISOR_QUOTA_INACTIVE(
                        3040,
                        "Quota hướng dẫn của giảng viên hiện không hoạt động",
                        HttpStatus.CONFLICT),

        ADVISOR_QUOTA_FULL(
                        3041,
                        "Giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ này",
                        HttpStatus.CONFLICT),

        ADVISOR_REGISTRATION_ALREADY_EXISTS(
                        3042,
                        "Bạn đã có đơn đăng ký GVHD chưa bị từ chối, không thể tạo đơn mới",
                        HttpStatus.CONFLICT),

        ADVISOR_NOT_ACTIVE(
                        3043,
                        "Giảng viên hiện không được phép nhận đăng ký trong học kỳ này",
                        HttpStatus.BAD_REQUEST),

        STUDENT_ACCOUNT_INACTIVE(
                        3044,
                        "Tài khoản sinh viên đang bị khóa hoặc không hoạt động",
                        HttpStatus.FORBIDDEN),

        STUDENT_NOTIFICATION_ACCOUNT_NOT_FOUND(
                        3045,
                        "Không tìm thấy tài khoản sinh viên để gửi thông báo",
                        HttpStatus.CONFLICT),
        TEACHER_PUBLIC_ID_REQUIRED(
                        3046,
                        "Vui lòng chọn giảng viên hướng dẫn",
                        HttpStatus.BAD_REQUEST),

        SEMESTER_PUBLIC_ID_REQUIRED(
                        3047,
                        "Vui lòng chọn học kỳ",
                        HttpStatus.BAD_REQUEST),

        ADVISOR_TOPIC_NAME_TOO_LONG(
                        3048,
                        "Tên đề tài không được vượt quá 500 ký tự",
                        HttpStatus.BAD_REQUEST),

        // TOPIC TITLE CONFIRMATION & CHANGE (PHASE 3 / STAGE 2)
        TOPIC_NAME_EMPTY(4000, "Tên đề tài không được để trống", HttpStatus.BAD_REQUEST),
        TOPIC_TITLE_DECISION_NULL(4000, "Vui lòng chọn quyết định phê duyệt hoặc từ chối", HttpStatus.BAD_REQUEST),
        TOPIC_TITLE_DECISION_INVALID(4000, "Quyết định chỉ được nhận giá trị APPROVED hoặc REJECTED",
                        HttpStatus.BAD_REQUEST),

        THESIS_TOPIC_NOT_FOUND(3049, "Không tìm thấy đề tài đồ án", HttpStatus.NOT_FOUND),
        TOPIC_TITLE_HISTORY_NOT_FOUND(3050, "Không tìm thấy yêu cầu chốt/đổi tên đề tài", HttpStatus.NOT_FOUND),
        TOPIC_TITLE_PENDING_EXISTS(3051, "Đề tài đang có yêu cầu chờ giảng viên hướng dẫn xác nhận",
                        HttpStatus.CONFLICT),
        TOPIC_TITLE_NOT_PENDING(3052, "Yêu cầu này đã được xử lý trước đó", HttpStatus.CONFLICT),
        TOPIC_CONFIRMATION_DEADLINE_NOT_FOUND(3053,
                        "Chưa cấu hình thời hạn nộp đề cương và cập nhật tên đề tài cho học kỳ này",
                        HttpStatus.NOT_FOUND),
        TOPIC_CONFIRMATION_DEADLINE_CLOSED(3054,
                        "Thời hạn nộp đề cương và cập nhật tên đề tài chưa mở hoặc đã kết thúc",
                        HttpStatus.FORBIDDEN),
        TOPIC_CONFIRMATION_GRADING_CLOSED(3055,
                        "Đã quá thời hạn giảng viên xác nhận tên đề tài, vui lòng liên hệ Trưởng bộ môn gia hạn chấm",
                        HttpStatus.FORBIDDEN),
        TOPIC_STAGE_INVALID_FOR_TITLE(3056, "Đề tài không ở giai đoạn hợp lệ để thực hiện thao tác này",
                        HttpStatus.CONFLICT),
        TOPIC_NOT_IN_PROGRESS(3057, "Đề tài không ở trạng thái đang thực hiện", HttpStatus.CONFLICT),
        TOPIC_NEW_NAME_UNCHANGED(3058, "Tên đề tài mới trùng với tên đề tài hiện tại", HttpStatus.BAD_REQUEST),

        // DEADLINES / MILESTONES (3059 - 3065)
        DEADLINE_NOT_FOUND(3059, "Không tìm thấy mốc thời hạn (deadline)", HttpStatus.NOT_FOUND),
        DEADLINE_TEMPLATE_NOT_FOUND(3060, "Không tìm thấy mốc thời hạn mẫu", HttpStatus.NOT_FOUND),
        DEADLINE_ALREADY_INITIALIZED(3061, "Học kỳ đã được khởi tạo danh sách mốc thời hạn", HttpStatus.CONFLICT),
        DEADLINE_INVALID_DATE_RANGE(3062, "Thời gian bắt đầu phải trước hoặc bằng thời gian kết thúc",
                        HttpStatus.BAD_REQUEST),
        DEFENSE_SESSION_REQUIRED(3209, "Vui lòng chọn ca bảo vệ cho sinh viên", HttpStatus.BAD_REQUEST),
        DEFENSE_SESSION_OVERLAP(3210, "Ca bảo vệ bị chồng giờ với ca khác trong Hội đồng", HttpStatus.CONFLICT),
        DEFENSE_SESSION_LIST_EMPTY(3211, "Danh sách ca bảo vệ không hợp lệ", HttpStatus.BAD_REQUEST),
        DEFENSE_SESSION_CANNOT_EDIT(3212,
                        "Không thể đổi ngày giờ ca bảo vệ đã có sinh viên được Hội đồng chấm điểm hoặc đã hoàn tất bảo vệ",
                        HttpStatus.CONFLICT),
        DEFENSE_SESSION_CHANGED(3213,
                        "Ca này vừa được người khác sửa. Vui lòng đóng hộp và mở lại để xem thông tin mới nhất",
                        HttpStatus.CONFLICT),
        DEFENSE_GRADER_SHEET_NOT_FOUND(3208, "Người chấm này chưa nộp phiếu hoặc không có trong bảng điểm của sinh viên",
                HttpStatus.NOT_FOUND),
        DEADLINE_SEQUENCE_INVALID(3207, "Thời gian bắt đầu của mốc không được sớm hơn thời gian kết thúc của mốc trước",
                HttpStatus.BAD_REQUEST),
        DEADLINE_SEMESTER_MISMATCH(3063, "Mốc thời hạn không thuộc học kỳ được chỉ định", HttpStatus.BAD_REQUEST),
        DEADLINE_OUT_OF_SEMESTER_RANGE(3183, "Thời gian của mốc phải nằm trong khoảng thời gian của học kỳ",
                        HttpStatus.BAD_REQUEST),
        DEADLINE_NOT_CONFIGURED(3064, "Mốc thời hạn chưa được thiết lập cho học kỳ này", HttpStatus.BAD_REQUEST),
        DEADLINE_NOT_OPEN(3065, "Thời hạn thực hiện chưa bắt đầu", HttpStatus.FORBIDDEN),
        DEADLINE_EXPIRED(3066, "Thời hạn thực hiện đã kết thúc", HttpStatus.FORBIDDEN),

        // VALIDATION KEYS FOR DEADLINE
        DEADLINE_LIST_EMPTY(4000, "Danh sách mốc thời hạn không được để trống", HttpStatus.BAD_REQUEST),
        DEADLINE_ID_REQUIRED(4000, "Mã mốc thời hạn không được để trống", HttpStatus.BAD_REQUEST),
        START_DATE_REQUIRED(4000, "Thời gian bắt đầu không được để trống", HttpStatus.BAD_REQUEST),
        END_DATE_REQUIRED(4000, "Thời gian kết thúc không được để trống", HttpStatus.BAD_REQUEST),

        // TEMPLATE FILE (tài liệu do Trưởng bộ môn quản lý)
        TEMPLATE_FILE_NOT_FOUND(3071, "Không tìm thấy tài liệu", HttpStatus.NOT_FOUND),
        TEMPLATE_FILE_EMPTY(4000, "Vui lòng chọn tài liệu cần tải lên", HttpStatus.BAD_REQUEST),
        TEMPLATE_FILE_EXTENSION_INVALID(4000,
                        "Định dạng tài liệu không được hỗ trợ (chỉ nhận PDF, DOC, DOCX, XLS, XLSX, PPT, PPTX, TXT, ZIP, RAR)",
                        HttpStatus.BAD_REQUEST),
        TEMPLATE_FILE_TYPE_EMPTY(4000, "Loại tài liệu không được để trống", HttpStatus.BAD_REQUEST),
        TEMPLATE_FILE_NAME_TOO_LONG(4000, "Tên tài liệu không được vượt quá 255 ký tự", HttpStatus.BAD_REQUEST),

        // COMMENTING LECTURER ASSIGNMENT (3067 - 3070)
        COMMENTING_LECTURER_CONFLICT_WITH_SUPERVISOR(3067,
                        "Giảng viên nhận xét không được trùng với giảng viên hướng dẫn của sinh viên",
                        HttpStatus.BAD_REQUEST),
        COMMENTING_LECTURER_NOT_FOUND(3068, "Không tìm thấy giảng viên nhận xét", HttpStatus.NOT_FOUND),
        NO_VALID_COMMENTING_LECTURER_AVAILABLE(3069, "Không có giảng viên nhận xét hợp lệ để phân công",
                        HttpStatus.BAD_REQUEST),
        NO_UNASSIGNED_STUDENTS_TO_DISTRIBUTE(3070, "Không còn sinh viên nào cần phân công giảng viên nhận xét",
                        HttpStatus.BAD_REQUEST),
        COMMENTING_TOPIC_NOT_CONFIRMED(3167,
                        "Chỉ phân công giảng viên nhận xét cho đề tài đã chốt tên (từ giai đoạn 2 trở lên)",
                        HttpStatus.CONFLICT),

        // VALIDATION KEYS FOR COMMENTING LECTURER
        COMMENTING_LECTURER_ID_REQUIRED(4000, "Mã giảng viên nhận xét không được để trống", HttpStatus.BAD_REQUEST),
        STUDENT_OR_TOPIC_LIST_EMPTY(4000, "Danh sách sinh viên hoặc đề tài không được để trống", HttpStatus.BAD_REQUEST),
        SEMESTER_ID_REQUIRED(4000, "Mã học kỳ không được để trống", HttpStatus.BAD_REQUEST),

        // OUTLINE SUBMISSION & REVIEW (PHASE 3 / STAGE 3) (3078 - 3088, 3100 - 3101)
        OUTLINE_FILE_EMPTY(4000, "File đề cương tải lên không được để trống", HttpStatus.BAD_REQUEST),
        OUTLINE_FILE_INVALID_FORMAT(4000,
                        "File đề cương chỉ hỗ trợ định dạng .doc, .docx hoặc .pdf",
                        HttpStatus.BAD_REQUEST),
        OUTLINE_FILE_TOO_LARGE(4000,
                        "Dung lượng file đề cương phải nhỏ hơn 10 MB",
                        HttpStatus.BAD_REQUEST),
        OUTLINE_TITLE_TOO_LONG(4000, "Tiêu đề đề cương không được vượt quá 500 ký tự", HttpStatus.BAD_REQUEST),
        OUTLINE_DECISION_NULL(4000, "Vui lòng chọn kết quả thẩm định đề cương", HttpStatus.BAD_REQUEST),
        OUTLINE_FEEDBACK_EMPTY(4000, "Vui lòng nhập ý kiến nhận xét đề cương", HttpStatus.BAD_REQUEST),
        OUTLINE_FEEDBACK_TOO_LONG(4000, "Ý kiến nhận xét đề cương không được vượt quá 500 ký tự", HttpStatus.BAD_REQUEST),

        THESIS_OUTLINE_NOT_FOUND(3078, "Không tìm thấy thông tin đề cương đồ án", HttpStatus.NOT_FOUND),
        OUTLINE_REVIEWER_NOT_ASSIGNED(3079, "Đề tài chưa được phân công giảng viên nhận xét đề cương",
                        HttpStatus.CONFLICT),
        OUTLINE_STAGE_INVALID(3080, "Đề tài không ở giai đoạn nộp hoặc thẩm định đề cương",
                        HttpStatus.CONFLICT),
        OUTLINE_ALREADY_FINALIZED(3081, "Đề cương đã được phê duyệt hoặc đã có kết quả cuối cùng, không thể nộp lại",
                        HttpStatus.CONFLICT),
        OUTLINE_NOT_SUBMITTED(3082, "Sinh viên chưa nộp file đề cương", HttpStatus.CONFLICT),
        OUTLINE_NOT_PENDING(3083, "Đề cương không ở trạng thái chờ thẩm định", HttpStatus.CONFLICT),
        OUTLINE_DEADLINE_NOT_FOUND(3084, "Chưa cấu hình thời hạn nộp đề cương cho học kỳ này", HttpStatus.NOT_FOUND),
        OUTLINE_SUBMISSION_DEADLINE_CLOSED(3085, "Thời hạn sinh viên nộp đề cương chưa mở hoặc đã kết thúc",
                        HttpStatus.FORBIDDEN),
        OUTLINE_GRADING_CLOSED(3086,
                        "Đã quá thời hạn giảng viên nhận xét đề cương, vui lòng liên hệ Trưởng bộ môn gia hạn",
                        HttpStatus.FORBIDDEN),
        OUTLINE_DECISION_INVALID_IN_SUBMISSION_PERIOD(3087,
                        "Trong thời gian nhận bài chỉ được chọn Đạt (APPROVED) hoặc Yêu cầu chỉnh sửa (REQUEST_CHANGES)",
                        HttpStatus.BAD_REQUEST),
        OUTLINE_DECISION_INVALID_IN_GRADING_PERIOD(3088,
                        "Trong thời gian gia hạn chấm chỉ được chọn Đạt (APPROVED) hoặc Không đạt (REJECTED)",
                        HttpStatus.BAD_REQUEST),
        // Duyệt đề cương song song với chốt tên đề tài (dải 3089 - 3099 đã dùng cho báo cáo Final)
        OUTLINE_TOPIC_TITLE_NOT_CONFIRMED(3100,
                        "Tên đề tài chưa được GVHD xác nhận, chưa thể duyệt đạt đề cương",
                        HttpStatus.CONFLICT),
        OUTLINE_TOPIC_TITLE_REQUIRED(3101,
                        "Đề tài chưa có tên chính thức, vui lòng chốt tên đề tài trước khi nộp đề cương",
                        HttpStatus.CONFLICT),

        // FINAL REPORT & PROGRESS REPORT (STAGE 4) (3089 - 3099)
        REPORT_FILE_EMPTY(4000, "File tải lên không được để trống", HttpStatus.BAD_REQUEST),
        REPORT_FILE_INVALID_FORMAT(4000,
                        "File tải lên chỉ nhận định dạng .doc, .docx hoặc .pdf",
                        HttpStatus.BAD_REQUEST),
        REPORT_FILE_TOO_LARGE(4000,
                        "File tải lên phải nhỏ hơn 10MB",
                        HttpStatus.BAD_REQUEST),
        FINAL_REPORT_DECISION_NULL(4000, "Vui lòng chọn kết quả thẩm định báo cáo", HttpStatus.BAD_REQUEST),
        PLAGIARISM_RATE_REQUIRED(4000, "Vui lòng nhập tỷ lệ đạo văn", HttpStatus.BAD_REQUEST),
        PLAGIARISM_RATE_INVALID(4000, "Tỷ lệ đạo văn phải nằm trong khoảng 0% đến 100%", HttpStatus.BAD_REQUEST),

        THESIS_FINAL_REPORT_NOT_FOUND(3089, "Không tìm thấy báo cáo Final của đề tài", HttpStatus.NOT_FOUND),
        REPORT_STAGE_INVALID(3090, "Đề tài chưa được duyệt đề cương hoặc không ở giai đoạn làm báo cáo",
                        HttpStatus.CONFLICT),
        FINAL_REPORT_ALREADY_FINALIZED(3091,
                        "Báo cáo đã được phê duyệt hoặc đã có kết quả cuối cùng, không thể nộp lại",
                        HttpStatus.CONFLICT),
        FINAL_REPORT_NOT_PENDING(3092, "Báo cáo không ở trạng thái chờ thẩm định", HttpStatus.CONFLICT),
        PROGRESS_REPORT_NOT_SUBMITTED(3093, "GVHD chưa nộp phiếu theo dõi tiến độ cho đề tài này",
                        HttpStatus.CONFLICT),
        REPORT_DEADLINE_NOT_FOUND(3094, "Chưa cấu hình thời hạn nộp báo cáo cho học kỳ này", HttpStatus.NOT_FOUND),
        FINAL_REPORT_SUBMISSION_DEADLINE_CLOSED(3095, "Thời hạn sinh viên nộp báo cáo chưa mở hoặc đã kết thúc",
                        HttpStatus.FORBIDDEN),
        PROGRESS_REPORT_DEADLINE_CLOSED(3096, "Thời hạn nộp phiếu theo dõi tiến độ chưa mở hoặc đã kết thúc",
                        HttpStatus.FORBIDDEN),
        FINAL_REPORT_GRADING_CLOSED(3097,
                        "Đã quá thời hạn GVHD thẩm định báo cáo, vui lòng liên hệ Trưởng bộ môn gia hạn",
                        HttpStatus.FORBIDDEN),
        FINAL_REPORT_DECISION_INVALID_IN_SUBMISSION_PERIOD(3098,
                        "Trong thời gian nhận bài chỉ được chọn Đạt (APPROVED) hoặc Yêu cầu chỉnh sửa (REQUEST_CHANGES)",
                        HttpStatus.BAD_REQUEST),
        FINAL_REPORT_DECISION_INVALID_IN_GRADING_PERIOD(3099,
                        "Trong thời gian gia hạn chấm chỉ được chọn Đạt (APPROVED) hoặc Không đạt (REJECTED)",
                        HttpStatus.BAD_REQUEST),

        // SCAN VÀ ĐỐI CHIẾU BÁO CÁO TRÙNG LẶP (PDF SCANNER)
        DOCUMENT_FILE_NAME_INVALID(4000,
                        "Tên file không đúng định dạng! Vui lòng đổi tên file theo định dạng Tenlop_MaSV_HoVaTen (VD: DHKTPM17A_22110001_NguyenVanAn.pdf)",
                        HttpStatus.BAD_REQUEST),
        PLAGIARISM_REPORT_FILE_REQUIRED(4000, "Vui lòng tải lên file PDF báo cáo kiểm tra trùng lặp!", HttpStatus.BAD_REQUEST),
        PLAGIARISM_REPORT_DATA_NOT_FOUND(4000, "Không tìm thấy dữ liệu tỷ lệ trùng lặp hợp lệ trên trang 1 của tài liệu. Vui lòng kiểm tra lại đúng mẫu báo cáo PDF!", HttpStatus.BAD_REQUEST),
        PLAGIARISM_SCORE_MISMATCH(4000, "Số liệu không khớp! Tỷ lệ trùng lặp bạn nhập khác với kết quả trong file báo cáo PDF. Vui lòng kiểm tra lại tài liệu!", HttpStatus.BAD_REQUEST),
        PLAGIARISM_RATE_EXCEEDED(4000, "Tỷ lệ trùng lặp trong báo cáo vượt quá ngưỡng cho phép (tối đa 35%). Đồ án không đủ điều kiện duyệt!", HttpStatus.BAD_REQUEST),
        EXPECTED_STUDENT_ID_REQUIRED(4000, "Mã sinh viên cần đối chiếu (expectedStudentId) không được để trống!", HttpStatus.BAD_REQUEST),
        PLAGIARISM_REPORT_STUDENT_ID_MISMATCH(4000, "Cảnh báo nhầm tài liệu! File báo cáo PDF có mã sinh viên không khớp với sinh viên đang duyệt.", HttpStatus.BAD_REQUEST),
        PDF_FILE_EMPTY(4000, "File PDF rỗng!", HttpStatus.BAD_REQUEST),
        PLAGIARISM_REPORT_INTERNAL_INCONSISTENCY(4000, "Phát hiện bất thường trong file PDF: 'Điểm trùng lặp' ở phần thông tin không khớp với biểu đồ kết quả!", HttpStatus.BAD_REQUEST),

        // DEFENSE COUNCIL (3101 - 3120)
        COUNCIL_NOT_FOUND(3101, "Không tìm thấy Hội đồng bảo vệ", HttpStatus.NOT_FOUND),
        COUNCIL_CANNOT_BE_MODIFIED(3102, "Không thể thay đổi thành viên của Hội đồng đã kết thúc hoặc đã hủy", HttpStatus.CONFLICT),
        COUNCIL_CHAIRPERSON_LIMIT_EXCEEDED(3103, "Hội đồng chỉ được có tối đa 1 Chủ tịch", HttpStatus.BAD_REQUEST),
        COUNCIL_SECRETARY_LIMIT_EXCEEDED(3104, "Hội đồng chỉ được có tối đa 1 Thư ký", HttpStatus.BAD_REQUEST),
        COUNCIL_MEMBER_LIMIT_EXCEEDED(3105, "Hội đồng chỉ được có tối đa 3 Ủy viên", HttpStatus.BAD_REQUEST),
        COUNCIL_DUPLICATE_TEACHER(3106, "Một giảng viên không thể giữ nhiều vai trò trong cùng một Hội đồng", HttpStatus.BAD_REQUEST),
        COUNCIL_DATES_INVALID(3107, "Ngày kết thúc bảo vệ phải sau ngày bắt đầu bảo vệ", HttpStatus.BAD_REQUEST),
        TOPIC_NOT_ELIGIBLE_FOR_DEFENSE(3108, "Đề tài sinh viên chưa đạt điều kiện báo cáo để ra bảo vệ", HttpStatus.CONFLICT),
        TOPIC_STUDENT_SUSPENDED(3109, "Sinh viên đang bị đình chỉ trong học kỳ này", HttpStatus.CONFLICT),
        TOPIC_ALREADY_ASSIGNED_TO_COUNCIL(3110, "Đề tài đã được gán vào một Hội đồng khác", HttpStatus.CONFLICT),
        DEFENSE_ASSIGNMENT_NOT_FOUND(3111, "Không tìm thấy phân công sinh viên trong Hội đồng", HttpStatus.NOT_FOUND),
        DEFENSE_ASSIGNMENT_CANNOT_REMOVE(3112, "Chỉ có thể gỡ sinh viên khi chưa phát sinh chấm điểm phản biện hoặc xếp ca bảo vệ", HttpStatus.CONFLICT),
        TOPIC_MAJOR_SEMESTER_MISMATCH(3113, "Đề tài không thuộc ngành hoặc học kỳ của Hội đồng", HttpStatus.BAD_REQUEST),
        COUNCIL_NAME_OR_CODE_EXIST(3114, "Mã hội đồng đã tồn tại trong học kỳ", HttpStatus.CONFLICT),
        COUNCIL_PUBLISHED_REQUIRES_FULL_MEMBERS(3115, "Hội đồng đã công bố chỉ được thay thế thành viên, phải giữ đủ 1 Chủ tịch, 1 Thư ký và 3 Ủy viên", HttpStatus.BAD_REQUEST),
        COUNCIL_MEMBER_CANNOT_BE_REPLACED(3116, "Không thể thay thành viên đã được phân công phản biện hoặc đã có phiếu chấm Hội đồng", HttpStatus.CONFLICT),
        COUNCIL_NOT_ACCEPTING_STUDENTS(3117, "Chỉ được gán sinh viên vào Hội đồng ở trạng thái Bản nháp hoặc Đã công bố", HttpStatus.CONFLICT),

        // DEFENSE - BƯỚC 12: PHÂN CÔNG GVPB, LỊCH PHẢN BIỆN & CHẤM PHẢN BIỆN
        COUNCIL_MEMBER_NOT_FOUND(3118, "Không tìm thấy thành viên Hội đồng", HttpStatus.NOT_FOUND),
        COUNCIL_ROLE_FORBIDDEN(3119, "Chỉ Chủ tịch hoặc Thư ký của Hội đồng mới được thực hiện thao tác này", HttpStatus.FORBIDDEN),
        NOT_COUNCIL_MEMBER(3120, "Bạn không phải là thành viên của Hội đồng này", HttpStatus.FORBIDDEN),
        COUNCIL_NOT_PUBLISHED(3121, "Hội đồng chưa được công bố", HttpStatus.CONFLICT),
        EXAMINER_ASSIGNMENT_STATUS_INVALID(3122, "Chỉ được phân công Giảng viên phản biện khi sinh viên đang ở trạng thái Đã gán vào hội đồng", HttpStatus.CONFLICT),
        EXAMINER_NOT_IN_COUNCIL(3123, "Giảng viên phản biện phải là thành viên của Hội đồng được phân công", HttpStatus.BAD_REQUEST),
        EXAMINER_DUPLICATE(3124, "Hai Giảng viên phản biện phải là hai người khác nhau", HttpStatus.BAD_REQUEST),
        EXAMINER_IS_SUPERVISOR(3125, "Giảng viên phản biện không được là Giảng viên hướng dẫn (chính hoặc đồng hướng dẫn) của đề tài", HttpStatus.BAD_REQUEST),
        EXAMINER_CANNOT_BE_REPLACED(3126, "Không thể thay Giảng viên phản biện đã nộp phiếu chấm hoặc đã đưa ra quyết định", HttpStatus.CONFLICT),
        EXAMINER_ASSIGNMENT_NOT_FOUND(3127, "Không tìm thấy phân công phản biện", HttpStatus.NOT_FOUND),
        NOT_ASSIGNED_EXAMINER(3128, "Bạn không phải là Giảng viên phản biện được phân công cho sinh viên này", HttpStatus.FORBIDDEN),
        EXAMINER_REVIEW_TIME_INVALID(3129, "Giờ bắt đầu phản biện phải trước giờ kết thúc", HttpStatus.BAD_REQUEST),
        EXAMINER_REVIEW_DATE_OUT_OF_RANGE(3130, "Ngày phản biện phải nằm trong mốc Hạn nộp phiếu chấm phản biện", HttpStatus.BAD_REQUEST),
        EXAMINER_GRADING_CLOSED(3131, "Ngoài thời gian chấm phản biện (chỉ trong mốc Hạn nộp phiếu chấm phản biện)", HttpStatus.CONFLICT),
        EXAMINER_DEFENSE_EDIT_INVALID(3180, "Trong buổi bảo vệ, Giảng viên phản biện chỉ được sửa điểm và nộp lại phiếu, không đổi quyết định phản biện", HttpStatus.BAD_REQUEST),
        DEFENSE_TRIAL_SCORE_INVALID(3181, "Bảng thử điểm phải đủ điểm từng GVHD, 2 GVPB, từ 3 đến 5 thành viên Hội đồng và mỗi điểm trong khoảng 0 - 10", HttpStatus.BAD_REQUEST),
        DEFENSE_TRIAL_SCORES_REQUIRED(4000, "Vui lòng nhập đủ điểm trong bảng thử điểm", HttpStatus.BAD_REQUEST),
        EXAMINER_REVIEW_LOCKED(3132, "Sinh viên đã được xếp ca bảo vệ, đã hoàn tất hoặc không còn thực hiện đồ án, không thể thay đổi phản biện", HttpStatus.CONFLICT),
        EXAMINER_TEMPLATE_NOT_CONFIGURED(3133, "Học kỳ chưa được cấu hình Rubric phiếu phản biện", HttpStatus.CONFLICT),
        EVALUATION_CRITERIA_INVALID(3134, "Tiêu chí chấm không thuộc Rubric của phiếu hoặc bị trùng", HttpStatus.BAD_REQUEST),
        EXAMINER_DECISION_INVALID(3137, "Quyết định phản biện chỉ được là Đồng ý (APPROVED) hoặc Không đồng ý (REJECTED)", HttpStatus.BAD_REQUEST),
        EXAMINER_QUESTIONS_REQUIRED(3182, "Vui lòng nhập đủ Câu hỏi 1 và Câu hỏi 2 trước khi nộp phiếu phản biện", HttpStatus.BAD_REQUEST),

        // DEFENSE - BƯỚC 13: XẾP CA BẢO VỆ
        DEFENSE_SLOT_NOT_ELIGIBLE(3138, "Chỉ được xếp ca bảo vệ cho sinh viên đã đạt phản biện (Đủ điều kiện bảo vệ hoặc Đã xếp ca)", HttpStatus.CONFLICT),
        DEFENSE_SLOT_TIME_INVALID(3139, "Thời gian bắt đầu ca bảo vệ phải trước thời gian kết thúc", HttpStatus.BAD_REQUEST),
        DEFENSE_SLOT_OUT_OF_DEADLINE(3140, "Ca bảo vệ phải nằm trong mốc Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN", HttpStatus.BAD_REQUEST),
        DEFENSE_SLOT_OUT_OF_COUNCIL_TIME(3141, "Ca bảo vệ phải nằm trong khung lịch bảo vệ của Hội đồng", HttpStatus.BAD_REQUEST),
        DEFENSE_SLOT_OVERLAP(3142, "Ca bảo vệ bị chồng lấn thời gian với ca của sinh viên khác trong Hội đồng", HttpStatus.CONFLICT),
        DEFENSE_SLOT_ORDER_DUPLICATE(3143, "Số thứ tự ca bảo vệ đã được dùng cho sinh viên khác trong Hội đồng", HttpStatus.CONFLICT),
        DEFENSE_SLOT_NOT_SCHEDULED(3144, "Sinh viên chưa được xếp ca bảo vệ", HttpStatus.CONFLICT),
        DEFENSE_ROOM_REQUIRED(3145, "Chưa nhập phòng bảo vệ và Hội đồng chưa có địa điểm mặc định", HttpStatus.BAD_REQUEST),
        COUNCIL_PERMISSION_DENIED(3146, "Vai trò của bạn trong Hội đồng không có quyền thực hiện thao tác này", HttpStatus.FORBIDDEN),

        COUNCIL_EXTERNAL_MEMBER_LIMIT_EXCEEDED(3184, "Số giảng viên ngoài trường phải ít hơn 1/2 tổng số thành viên Hội đồng (tối đa 2/5)", HttpStatus.BAD_REQUEST),
        COUNCIL_CANNOT_BE_DELETED(3185, "Không thể xóa Hội đồng đã kết thúc, đã có sinh viên, phân công phản biện hoặc phiếu chấm", HttpStatus.CONFLICT),

        // DEFENSE - BƯỚC 11: TẠO HỘI ĐỒNG THEO TỔNG SỐ LƯỢNG
        COUNCIL_QUANTITY_NOT_GREATER_THAN_EXISTING(3146, "Số lượng hội đồng phải lớn hơn số hội đồng hiện có của ngành trong học kỳ", HttpStatus.CONFLICT),

        // DEFENSE - BƯỚC 14: CHẤM ĐIỂM HỘI ĐỒNG, BIÊN BẢN, HOÀN TẤT BẢO VỆ
        COUNCIL_TEMPLATE_NOT_CONFIGURED(3147, "Học kỳ chưa được cấu hình Rubric phiếu Hội đồng", HttpStatus.CONFLICT),
        ADVISOR_TEMPLATE_NOT_CONFIGURED(3148, "Học kỳ chưa được cấu hình Rubric phiếu hướng dẫn", HttpStatus.CONFLICT),
        DEFENSE_EVALUATION_NOT_ALLOWED(3149, "Sinh viên chưa đạt phản biện, đã hoàn tất bảo vệ hoặc không còn thực hiện đồ án, không thể thao tác chấm điểm / biên bản bảo vệ", HttpStatus.CONFLICT),
        DEFENSE_MINUTES_NOT_FOUND(3150, "Thư ký chưa lập biên bản bảo vệ cho sinh viên này", HttpStatus.NOT_FOUND),
        DEFENSE_MINUTES_FINALIZED(3151, "Biên bản bảo vệ đã được chốt, không thể chỉnh sửa", HttpStatus.CONFLICT),
        DEFENSE_MINUTES_INCOMPLETE(3152, "Biên bản phải có đủ tóm tắt trình bày, nội dung hỏi đáp và kết luận của Hội đồng trước khi chốt", HttpStatus.BAD_REQUEST),
        DEFENSE_REVISION_FLAG_REQUIRED(3153, "Phải chọn sinh viên có phải chỉnh sửa và nộp lại báo cáo sau bảo vệ hay không trước khi chốt biên bản", HttpStatus.BAD_REQUEST),
        DEFENSE_REVISION_REQUIREMENT_REQUIRED(3154, "Phải nhập nội dung Hội đồng yêu cầu chỉnh sửa khi chọn sinh viên phải nộp lại báo cáo", HttpStatus.BAD_REQUEST),
        DEFENSE_MINUTES_NOT_FINALIZED(3155, "Thư ký chưa chốt biên bản bảo vệ", HttpStatus.CONFLICT),
        DEFENSE_COUNCIL_SCORE_INCOMPLETE(3156, "Chưa đủ tối thiểu 3 thành viên Hội đồng nộp phiếu chấm bảo vệ", HttpStatus.CONFLICT),
        DEFENSE_SCORE_INCOMPLETE(3157, "Chưa đủ điểm Hướng dẫn, Phản biện hoặc Hội đồng để hoàn tất bảo vệ", HttpStatus.CONFLICT),
        NOT_MAIN_SUPERVISOR(3159, "Chỉ Giảng viên hướng dẫn hoặc Giảng viên đồng hướng dẫn của đề tài mới được chấm phiếu hướng dẫn", HttpStatus.FORBIDDEN),
        ADVISOR_EVALUATION_NOT_ALLOWED(3160, "Đề tài chưa đến giai đoạn chấm điểm hướng dẫn, đã hoàn tất bảo vệ hoặc không còn thực hiện", HttpStatus.CONFLICT),
        ADVISOR_EVALUATION_DEADLINE_CLOSED(3161, "Ngoài thời gian chấm phiếu hướng dẫn (cùng mốc nộp báo cáo ĐATN & Phiếu theo dõi tiến độ)", HttpStatus.CONFLICT),

        // DEFENSE - BƯỚC 14 PHA 3B: NỘP LẠI BÁO CÁO SAU BẢO VỆ
        DEFENSE_REVISION_NOT_FOUND(3162, "Không tìm thấy yêu cầu chỉnh sửa báo cáo sau bảo vệ", HttpStatus.NOT_FOUND),
        DEFENSE_REVISION_SUBMIT_NOT_ALLOWED(3163, "Chỉ được nộp bản sửa khi yêu cầu đang ở trạng thái Chờ nộp hoặc Bị trả lại", HttpStatus.CONFLICT),
        DEFENSE_REVISION_REVIEW_NOT_ALLOWED(3164, "Chỉ được duyệt bản sửa đang ở trạng thái Đã nộp – chờ duyệt", HttpStatus.CONFLICT),
        DEFENSE_REVISION_DECISION_INVALID(3165, "Kết quả duyệt chỉ được là Duyệt (APPROVED) hoặc Trả lại (RETURNED)", HttpStatus.BAD_REQUEST),
        DEFENSE_REVISION_REVIEW_NOTE_REQUIRED(3166, "Phải nhập lý do khi trả lại bản sửa", HttpStatus.BAD_REQUEST),
        DEFENSE_REVISION_REVIEW_DEADLINE_PASSED(3216, "Đã hết hạn hoàn thiện hồ sơ sau bảo vệ, không thể duyệt hoặc trả lại bản sửa", HttpStatus.CONFLICT),

        // DEFENSE - BƯỚC 12 - validate request
        EXAMINER_MEMBER_1_NULL(4000, "Chưa chọn Giảng viên phản biện 1", HttpStatus.BAD_REQUEST),
        EXAMINER_MEMBER_2_NULL(4000, "Chưa chọn Giảng viên phản biện 2", HttpStatus.BAD_REQUEST),
        EXAMINER_BATCH_EMPTY(4000, "Chưa có sinh viên nào để lưu phân công phản biện", HttpStatus.BAD_REQUEST),
        EXAMINER_BATCH_TOO_LARGE(4000, "Mỗi lần lưu phân công tối đa 500 sinh viên", HttpStatus.BAD_REQUEST),
        DEFENSE_ASSIGNMENT_ID_NULL(4000, "Thiếu mã phân công sinh viên trong Hội đồng", HttpStatus.BAD_REQUEST),
        REVIEW_DATE_NULL(4000, "Ngày phản biện không được để trống", HttpStatus.BAD_REQUEST),
        REVIEW_START_TIME_NULL(4000, "Giờ bắt đầu phản biện không được để trống", HttpStatus.BAD_REQUEST),
        REVIEW_END_TIME_NULL(4000, "Giờ kết thúc phản biện không được để trống", HttpStatus.BAD_REQUEST),
        REVIEW_LOCATION_EMPTY(4000, "Địa điểm phản biện không được để trống", HttpStatus.BAD_REQUEST),
        REVIEW_LOCATION_TOO_LONG(4000, "Địa điểm phản biện tối đa 255 ký tự", HttpStatus.BAD_REQUEST),
        EXAMINER_DECISION_NULL(4000, "Quyết định phản biện không được để trống", HttpStatus.BAD_REQUEST),
        EVALUATION_CRITERIA_ID_NULL(4000, "Mã tiêu chí chấm không được để trống", HttpStatus.BAD_REQUEST),
        REVIEW_FILE_EMPTY(4000, "File nhận xét phản biện không được để trống", HttpStatus.BAD_REQUEST),
        REVIEW_FILE_INVALID_FORMAT(4000, "File nhận xét phản biện chỉ chấp nhận định dạng PDF, DOC, DOCX", HttpStatus.BAD_REQUEST),

        // DEFENSE - BƯỚC 13 - validate request
        DEFENSE_SLOT_ORDER_NULL(4000, "Số thứ tự ca bảo vệ không được để trống", HttpStatus.BAD_REQUEST),
        DEFENSE_SLOT_ORDER_MIN(4000, "Số thứ tự ca bảo vệ phải lớn hơn hoặc bằng 1", HttpStatus.BAD_REQUEST),
        DEFENSE_SLOT_START_NULL(4000, "Thời gian bắt đầu ca bảo vệ không được để trống", HttpStatus.BAD_REQUEST),
        DEFENSE_SLOT_END_NULL(4000, "Thời gian kết thúc ca bảo vệ không được để trống", HttpStatus.BAD_REQUEST),
        DEFENSE_ROOM_TOO_LONG(4000, "Phòng bảo vệ tối đa 255 ký tự", HttpStatus.BAD_REQUEST),
        DEFENSE_SESSION_NAME_EMPTY(4000, "Tên ca bảo vệ không được để trống", HttpStatus.BAD_REQUEST),
        DEFENSE_SESSION_NAME_TOO_LONG(4000, "Tên ca bảo vệ tối đa 100 ký tự", HttpStatus.BAD_REQUEST),
        DEFENSE_SESSION_DATE_NULL(4000, "Ngày diễn ra ca bảo vệ không được để trống", HttpStatus.BAD_REQUEST),
        DEFENSE_SESSION_START_NULL(4000, "Giờ bắt đầu ca bảo vệ không được để trống", HttpStatus.BAD_REQUEST),
        DEFENSE_SESSION_UPDATE_INVALID(4000, "Dữ liệu sửa ca bảo vệ không hợp lệ", HttpStatus.BAD_REQUEST),
        DEFENSE_SESSION_END_NULL(4000, "Giờ kết thúc ca bảo vệ không được để trống", HttpStatus.BAD_REQUEST),

        // DEFENSE - BƯỚC 13: CA BẢO VỆ (nhóm sinh viên theo ca do Chủ tịch / Thư ký tự đặt tên)
        DEFENSE_SESSION_NOT_FOUND(3186, "Không tìm thấy ca bảo vệ", HttpStatus.NOT_FOUND),
        DEFENSE_SESSION_TIME_INVALID(3187, "Giờ bắt đầu ca bảo vệ phải trước giờ kết thúc", HttpStatus.BAD_REQUEST),
        DEFENSE_SESSION_NOT_IN_COUNCIL(3188, "Ca bảo vệ không thuộc Hội đồng của sinh viên", HttpStatus.BAD_REQUEST),
        DEFENSE_SESSION_CANNOT_DELETE(3189, "Không thể xóa ca bảo vệ đã có sinh viên được Hội đồng chấm điểm hoặc đã hoàn tất bảo vệ", HttpStatus.CONFLICT),
        DEFENSE_SESSION_NAME_DUPLICATE(3190, "Tên ca bảo vệ đã tồn tại trong Hội đồng", HttpStatus.CONFLICT),
        EXAMINER_BATCH_DUPLICATE_STUDENT(3191, "Một sinh viên xuất hiện nhiều lần trong danh sách phân công phản biện", HttpStatus.BAD_REQUEST),

        // DEFENSE COUNCIL - validate request
        COUNCIL_QUANTITY_NULL(4000, "Số lượng hội đồng không được để trống", HttpStatus.BAD_REQUEST),
        COUNCIL_QUANTITY_MIN(4000, "Số lượng hội đồng tối thiểu là 1", HttpStatus.BAD_REQUEST),
        COUNCIL_DEFENSE_START_NULL(4000, "Thời gian bắt đầu bảo vệ không được để trống", HttpStatus.BAD_REQUEST),
        COUNCIL_DEFENSE_END_NULL(4000, "Thời gian kết thúc bảo vệ không được để trống", HttpStatus.BAD_REQUEST),
        COUNCIL_MEMBERS_EMPTY(4000, "Danh sách thành viên hội đồng không được để trống", HttpStatus.BAD_REQUEST),
        COUNCIL_MEMBERS_SIZE_EXCEEDED(4000, "Hội đồng tối đa 5 thành viên", HttpStatus.BAD_REQUEST),
        COUNCIL_MEMBER_TEACHER_NULL(4000, "ID giảng viên không được để trống", HttpStatus.BAD_REQUEST),
        COUNCIL_MEMBER_ROLE_NULL(4000, "Vai trò thành viên không được để trống", HttpStatus.BAD_REQUEST),
        COUNCIL_TOPIC_LIST_EMPTY(4000, "Danh sách đề tài sinh viên không được để trống", HttpStatus.BAD_REQUEST),
        // CẤU HÌNH RUBRIC CHẤM ĐIỂM (3101 - 3103, 3106 - 3109, 3113, 3123 - 3127)
        EVALUATION_TEMPLATE_NOT_FOUND(3101, "Không tìm thấy rubric chấm điểm", HttpStatus.NOT_FOUND),
        EVALUATION_TEMPLATE_NOT_EDITABLE(3102,
                        "Chỉ được sửa nội dung rubric Nháp, hoặc rubric đã áp dụng (chưa hết áp dụng) mà chưa có phiếu chấm. Muốn thay đổi, hãy nhân bản để tạo rubric mới",
                        HttpStatus.CONFLICT),
        EVALUATION_TEMPLATE_NOT_READY_TO_APPLY(3103,
                        "Rubric chưa đủ điều kiện áp dụng: tổng trọng số phải đúng 100% và mỗi nhóm có ít nhất 1 tiêu chí",
                        HttpStatus.BAD_REQUEST),
        EVALUATION_TEMPLATE_HAS_SHEETS(3106, "Rubric đã có phiếu chấm sử dụng, không thể thay đổi", HttpStatus.CONFLICT),
        EVALUATION_TEMPLATE_NOT_DRAFT(3107, "Chỉ được xóa hoặc áp dụng rubric Nháp", HttpStatus.CONFLICT),
        EVALUATION_TEMPLATE_IN_USE(3108, "Rubric đang được học kỳ hoặc phiếu chấm sử dụng, không thể xóa",
                        HttpStatus.CONFLICT),
        EVALUATION_TEMPLATE_VERSION_CONFLICT(3109,
                        "Rubric đã được người khác cập nhật, vui lòng tải lại trang trước khi lưu", HttpStatus.CONFLICT),
        EVALUATION_TREE_ITEM_INVALID(3113,
                        "Nhóm tiêu chí hoặc tiêu chí không thuộc rubric này, hoặc bị gửi trùng", HttpStatus.BAD_REQUEST),
        // Khoảng học kỳ áp dụng (dùng 3123+ vì 3115 - 3122 đã thuộc nhóm chấm điểm)
        EVALUATION_TEMPLATE_FROM_SEMESTER_ENDED(3123, "\"Từ kỳ\" phải là học kỳ chưa kết thúc", HttpStatus.BAD_REQUEST),
        EVALUATION_TEMPLATE_SEMESTER_RANGE_INVALID(3124, "\"Đến kỳ\" không được bắt đầu trước \"Từ kỳ\"",
                        HttpStatus.BAD_REQUEST),
        // Service dựng message động nêu tên rubric bị trùng
        EVALUATION_TEMPLATE_SEMESTER_OVERLAP(3125,
                        "Khoảng học kỳ bị trùng với rubric khác cùng loại. Hãy sửa \"Đến kỳ\" của rubric đó trước",
                        HttpStatus.CONFLICT),
        // Service dựng message động nêu tên học kỳ
        EVALUATION_TEMPLATE_SEMESTER_HAS_SHEETS_EXCLUDED(3126,
                        "Không thể bỏ học kỳ đã có phiếu chấm ra khỏi khoảng áp dụng của rubric", HttpStatus.CONFLICT),
        EVALUATION_TEMPLATE_NOT_APPLIED_STATUS(3127,
                        "Chỉ được sửa kỳ áp dụng hoặc hủy áp dụng rubric Sắp áp dụng / Đang áp dụng", HttpStatus.CONFLICT),

        // Validate dữ liệu rubric
        EVALUATION_TYPE_NULL(4000, "Vui lòng chọn loại phiếu chấm", HttpStatus.BAD_REQUEST),
        EVALUATION_TEMPLATE_NAME_EMPTY(4000, "Tên rubric không được để trống", HttpStatus.BAD_REQUEST),
        EVALUATION_TEMPLATE_NAME_TOO_LONG(4000, "Tên rubric tối đa 255 ký tự", HttpStatus.BAD_REQUEST),
        EVALUATION_TEMPLATE_VERSION_NULL(4000, "Thiếu phiên bản rubric, vui lòng tải lại trang", HttpStatus.BAD_REQUEST),
        EVALUATION_FROM_SEMESTER_NULL(4000, "Vui lòng chọn \"Từ kỳ\"", HttpStatus.BAD_REQUEST),
        EVALUATION_GROUP_NAME_EMPTY(4000, "Tên nhóm tiêu chí không được để trống", HttpStatus.BAD_REQUEST),
        EVALUATION_GROUP_NAME_TOO_LONG(4000, "Tên nhóm tiêu chí tối đa 255 ký tự", HttpStatus.BAD_REQUEST),
        EVALUATION_CRITERIA_NAME_EMPTY(4000, "Tên tiêu chí không được để trống", HttpStatus.BAD_REQUEST),
        EVALUATION_CRITERIA_NAME_TOO_LONG(4000, "Tên tiêu chí tối đa 500 ký tự", HttpStatus.BAD_REQUEST),
        EVALUATION_CRITERIA_WEIGHT_NULL(4000, "Trọng số tiêu chí không được để trống", HttpStatus.BAD_REQUEST),
        EVALUATION_CRITERIA_WEIGHT_INVALID(4000,
                        "Trọng số tiêu chí phải lớn hơn 0%, tối đa 100% và tối đa 2 chữ số thập phân",
                        HttpStatus.BAD_REQUEST),

        // Chấm điểm (phiếu chấm)
        EVALUATION_SHEET_NOT_FOUND(3115, "Không tìm thấy phiếu chấm", HttpStatus.NOT_FOUND),
        SEMESTER_ADVISOR_TEMPLATE_NOT_ASSIGNED(3116, "Học kỳ chưa có rubric áp dụng cho phiếu hướng dẫn",
                        HttpStatus.CONFLICT),
        GRADING_TOPIC_NOT_ELIGIBLE(3117,
                        "Đề tài chưa được duyệt báo cáo, đã bảo vệ xong hoặc không còn trong quá trình thực hiện, không thể chấm điểm",
                        HttpStatus.CONFLICT),
        EVALUATION_SHEET_ALREADY_SUBMITTED(3118, "Phiếu đã nộp, không thể lưu nháp. Vui lòng nộp lại phiếu",
                        HttpStatus.CONFLICT),
        EVALUATION_SHEET_INCOMPLETE(3119, "Phải chấm đủ mọi tiêu chí trước khi nộp phiếu", HttpStatus.BAD_REQUEST),
        EVALUATION_GENERAL_COMMENT_REQUIRED(3120, "Vui lòng nhập nhận xét trước khi nộp phiếu", HttpStatus.BAD_REQUEST),
        EVALUATION_CRITERIA_NOT_IN_TEMPLATE(3121, "Tiêu chí không thuộc rubric của phiếu chấm", HttpStatus.BAD_REQUEST),
        EVALUATION_CRITERIA_DUPLICATED(3122, "Một tiêu chí bị gửi lên nhiều lần", HttpStatus.BAD_REQUEST),
        ADVISOR_GRADING_LOCKED(3168,
                        "Đã qua thời gian tổ chức hội đồng bảo vệ, không thể chấm hoặc sửa điểm hướng dẫn",
                        HttpStatus.FORBIDDEN),

        // Lịch bảo vệ giữa các Hội đồng / chuyển sinh viên sang Hội đồng khác
        DEFENSE_SLOT_ROOM_CONFLICT(3193, "Phòng đã có ca bảo vệ trùng giờ ở Hội đồng khác", HttpStatus.CONFLICT),
        DEFENSE_SLOT_MEMBER_CONFLICT(3194, "Thành viên Hội đồng đã có ca bảo vệ trùng giờ ở Hội đồng khác",
                        HttpStatus.CONFLICT),
        DEFENSE_SLOT_OUT_OF_SESSION(3195, "Giờ bảo vệ phải nằm trong ngày và khung giờ của ca bảo vệ đã chọn",
                        HttpStatus.BAD_REQUEST),
        COUNCIL_SCHEDULE_MOVE_INVALID(3196, "Không thể đổi lịch Hội đồng vì có ca bảo vệ không còn hợp lệ",
                        HttpStatus.CONFLICT),
        DEFENSE_SCHEDULE_REVIEW_NOT_ENDED(3219, "Chưa hết thời gian phản biện, chưa thể phân ca bảo vệ",
                        HttpStatus.CONFLICT),
        DEFENSE_SCHEDULE_REVIEW_DEADLINE_NOT_CONFIGURED(3220,
                        "Học kỳ chưa thiết lập mốc Giảng viên phản biện nộp nhận xét, chưa thể phân ca bảo vệ",
                        HttpStatus.CONFLICT),
        DEFENSE_SESSION_FINALIZED(3217, "Ca bảo vệ đã được chốt, không thể chấm hoặc thay đổi nữa",
                        HttpStatus.CONFLICT),
        DEFENSE_SESSION_NOT_STARTED(3218, "Chưa đến giờ bắt đầu ca bảo vệ, chưa thể chốt ca", HttpStatus.CONFLICT),
        DEFENSE_GRADING_NOT_STARTED(3215, "Chưa đến giờ bắt đầu ca bảo vệ của sinh viên, chưa thể chấm điểm Hội đồng",
                        HttpStatus.CONFLICT),
        COUNCIL_OUT_OF_DEFENSE_DEADLINE(3214,
                        "Thời gian bảo vệ của Hội đồng phải nằm trong mốc Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN",
                        HttpStatus.BAD_REQUEST),
        DEFENSE_ASSIGNMENT_TRANSFER_INVALID(3197, "Không thể chuyển sinh viên sang Hội đồng đã chọn",
                        HttpStatus.CONFLICT),

        // Chấm / biên bản / hoàn tất bảo vệ, lịch phản biện
        EXAMINER_SCORE_BELOW_PASS_IN_DEFENSE(3198,
                        "Sinh viên đã ra Hội đồng: không thể sửa điểm làm điểm phản biện trung bình xuống dưới mức đạt",
                        HttpStatus.CONFLICT),
        DEFENSE_MINUTES_NOT_REOPENABLE(3199, "Chỉ mở lại được biên bản đã chốt", HttpStatus.CONFLICT),
        DEFENSE_COMPLETE_TOO_EARLY(3200, "Chưa đến giờ bảo vệ, không thể hoàn tất", HttpStatus.CONFLICT),
        DEFENSE_COUNCIL_DRAFT_PENDING(3201, "Còn thành viên Hội đồng đang để phiếu nháp", HttpStatus.CONFLICT),
        EXAMINER_REVIEW_IN_PAST(3202, "Lịch phản biện phải ở thời điểm chưa diễn ra", HttpStatus.BAD_REQUEST),
        EXAMINER_REVIEW_TEACHER_CONFLICT(3203, "Giảng viên đã có lịch phản biện khác trùng giờ", HttpStatus.CONFLICT),
        EXAMINER_REVIEW_NOT_IN_COUNCIL(3205, "Suất phản biện không thuộc Hội đồng đang xếp lịch", HttpStatus.BAD_REQUEST),
        REVIEW_STUDENTS_EMPTY(3206, "Vui lòng chọn ít nhất 1 sinh viên để xếp lịch phản biện", HttpStatus.BAD_REQUEST),
        EXAMINER_REVIEW_STUDENT_CONFLICT(3204, "Sinh viên đã có lịch phản biện khác trùng giờ", HttpStatus.CONFLICT),

        // Validate dữ liệu Hội đồng
        COUNCIL_MEMBER_NULL(4000, "Danh sách thành viên Hội đồng không được chứa phần tử rỗng", HttpStatus.BAD_REQUEST),
        COUNCIL_TOPIC_NULL(4000, "Danh sách đề tài không được chứa phần tử rỗng", HttpStatus.BAD_REQUEST),
        COUNCIL_ASSIGNMENT_LIST_EMPTY(4000, "Danh sách sinh viên cần chuyển không được để trống", HttpStatus.BAD_REQUEST),
        COUNCIL_LOCATION_TOO_LONG(4000, "Địa điểm Hội đồng tối đa 255 ký tự", HttpStatus.BAD_REQUEST),
        EXAMINER_BATCH_ITEM_NULL(4000, "Danh sách phân công phản biện không được chứa phần tử rỗng", HttpStatus.BAD_REQUEST),
        EVALUATION_CRITERIA_ITEM_NULL(4000, "Danh sách điểm tiêu chí không được chứa phần tử rỗng", HttpStatus.BAD_REQUEST),
        EVALUATION_TEXT_TOO_LONG(4000, "Nhận xét / câu hỏi tối đa 10000 ký tự", HttpStatus.BAD_REQUEST),
        DEFENSE_MINUTES_TEXT_TOO_LONG(4000, "Mỗi mục của biên bản tối đa 10000 ký tự", HttpStatus.BAD_REQUEST),
        DEFENSE_REVIEW_NOTE_TOO_LONG(4000, "Ghi chú tối đa 10000 ký tự", HttpStatus.BAD_REQUEST),

        // Validate dữ liệu phiếu chấm
        EVALUATION_DETAILS_REQUIRED(4000, "Danh sách điểm tiêu chí không được để trống", HttpStatus.BAD_REQUEST),
        EVALUATION_CRITERIA_ID_REQUIRED(4000, "Mã tiêu chí không được để trống", HttpStatus.BAD_REQUEST),
        EVALUATION_SCORE_INVALID(4000, "Điểm tiêu chí phải từ 0 đến 10, tối đa 1 chữ số thập phân",
                        HttpStatus.BAD_REQUEST),
        ;

        // Info code
        private int code;
        private String message;
        private HttpStatus httpStatus;

        ErrorCode(int code, String message, HttpStatus httpStatus) {
                this.code = code;
                this.message = message;
                this.httpStatus = httpStatus;
        }
}
