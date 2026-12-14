-- =====================================================================
-- Chuẩn bị cho bộ test luồng (full_flow). Chạy 1 lần sau 00_reset_flow.sql.
--   1. Sao lưu mốc thời hạn của học kỳ đang diễn ra (để khôi phục sau khi test)
--   2. Mở khóa danh sách phân công GVHD của học kỳ (để SV đăng ký lại được)
--   3. Tạo procedure flow_phase(n): đặt 9 mốc thời hạn theo từng pha của luồng,
--      tính từ NOW(), để không phải chờ ngày thật.
-- Chỉ chạy trên DB test.
-- =====================================================================
SET NAMES utf8mb4;
SET SQL_SAFE_UPDATES = 0;

SET @sem = (SELECT id FROM semester WHERE status = 'ONGOING' ORDER BY id LIMIT 1);

-- 1. Sao lưu (chỉ tạo nếu chưa có, chạy lại không ghi đè bản sao lưu cũ)
CREATE TABLE IF NOT EXISTS flow_backup_semester_deadlines AS
SELECT * FROM semester_deadlines WHERE semester_id = @sem;

CREATE TABLE IF NOT EXISTS flow_backup_semester AS
SELECT id, is_advisor_assignment_locked, advisor_assignment_locked_at, advisor_assignment_locked_by
FROM semester WHERE id = @sem;

-- 2. Mở khóa phân công GVHD
UPDATE semester
SET is_advisor_assignment_locked = b'0',
    advisor_assignment_locked_at = NULL,
    advisor_assignment_locked_by = NULL
WHERE id = @sem;

-- 3. Procedure đặt mốc
DROP PROCEDURE IF EXISTS flow_set_deadline;
DROP PROCEDURE IF EXISTS flow_phase;

DELIMITER $$

-- p_major_code = NULL -> mốc GLOBAL (major_id NULL), ngược lại mốc theo ngành
-- p_status = NULL -> tự tính theo NOW() (NOT_STARTED / IN_PROGRESS / COMPLETED)
CREATE PROCEDURE flow_set_deadline(
    IN p_code VARCHAR(100), IN p_major_code VARCHAR(20),
    IN p_start DATETIME, IN p_end DATETIME, IN p_status VARCHAR(20))
BEGIN
    DECLARE v_sem BIGINT;
    DECLARE v_tpl BIGINT;
    DECLARE v_major BIGINT DEFAULT NULL;
    DECLARE v_status VARCHAR(20);

    SET v_sem = (SELECT id FROM semester WHERE status = 'ONGOING' ORDER BY id LIMIT 1);
    SET v_tpl = (SELECT id FROM deadline_templates WHERE code = p_code);
    IF p_major_code IS NOT NULL THEN
        SET v_major = (SELECT id FROM major WHERE code = p_major_code);
    END IF;

    SET v_status = COALESCE(p_status,
        CASE WHEN NOW() < p_start THEN 'NOT_STARTED'
             WHEN NOW() > p_end   THEN 'COMPLETED'
             ELSE 'IN_PROGRESS' END);

    IF EXISTS (SELECT 1 FROM semester_deadlines
               WHERE semester_id = v_sem AND template_id = v_tpl AND major_id <=> v_major) THEN
        UPDATE semester_deadlines
        SET start_date = p_start, end_date = p_end, status = v_status, updated_at = NOW()
        WHERE semester_id = v_sem AND template_id = v_tpl AND major_id <=> v_major;
    ELSE
        INSERT INTO semester_deadlines (public_id, created_at, updated_at, start_date, end_date, status, semester_id, template_id, major_id)
        VALUES (UUID_TO_BIN(UUID()), NOW(), NOW(), p_start, p_end, v_status, v_sem, v_tpl, v_major);
    END IF;
END$$

-- Đặt cả 9 mốc theo pha. Mốc GLOBAL dùng chung cho mọi ngành trong học kỳ,
-- mốc DANH_GIA đặt riêng cho ngành AI01.
--   1: SV đăng ký GVHD, GV duyệt/từ chối
--   2: TBM duyệt/phân công/chốt danh sách GVHD (hết hạn đăng ký)
--   3: SV chốt tên + nộp đề cương, GV nhận xét chấm đề cương
--   4: GVHD nộp phiếu theo dõi, SV nộp báo cáo Final, GVHD thẩm định
--   5: TBM lập hội đồng, phân công GVPB, GVPB lên lịch + chấm + quyết định, GVHD chấm phiếu hướng dẫn
--   6: Hội đồng xếp lịch bảo vệ, chấm điểm, biên bản, hoàn tất bảo vệ
--   7: SV nộp hồ sơ chỉnh sửa sau bảo vệ, hội đồng duyệt
CREATE PROCEDURE flow_phase(IN p_phase INT)
BEGIN
    DECLARE n DATETIME DEFAULT NOW();
    DECLARE pastS DATETIME DEFAULT n - INTERVAL 3 DAY;
    DECLARE pastE DATETIME DEFAULT n - INTERVAL 5 MINUTE;
    DECLARE openS DATETIME DEFAULT n - INTERVAL 5 MINUTE;

    -- Mặc định: mốc đã qua (COMPLETED)
    CALL flow_set_deadline('DANG_KY_GVHD', NULL, pastS - INTERVAL 1 DAY, pastE - INTERVAL 2 DAY, NULL);
    CALL flow_set_deadline('TBM_CHOT_DS_GVHD_DU_KIEN', NULL, pastS - INTERVAL 1 DAY, pastE - INTERVAL 1 DAY, NULL);

    IF p_phase = 1 THEN
        CALL flow_set_deadline('DANG_KY_GVHD',                  NULL,  openS, n + INTERVAL 1 DAY, NULL);
        CALL flow_set_deadline('TBM_CHOT_DS_GVHD_DU_KIEN',      NULL,  n + INTERVAL 1 DAY, n + INTERVAL 2 DAY, NULL);
        CALL flow_set_deadline('SV_CHINH_SUA_NOP_LAI_DE_CUONG', NULL,  n + INTERVAL 2 DAY, n + INTERVAL 4 DAY, NULL);
        CALL flow_set_deadline('NOP_BAO_CAO_VA_PHIEU_THEO_DOI', NULL,  n + INTERVAL 4 DAY, n + INTERVAL 6 DAY, NULL);
    ELSEIF p_phase = 2 THEN
        CALL flow_set_deadline('DANG_KY_GVHD',                  NULL,  pastS, pastE, NULL);
        CALL flow_set_deadline('TBM_CHOT_DS_GVHD_DU_KIEN',      NULL,  openS, n + INTERVAL 1 DAY, NULL);
        CALL flow_set_deadline('SV_CHINH_SUA_NOP_LAI_DE_CUONG', NULL,  n + INTERVAL 1 DAY, n + INTERVAL 3 DAY, NULL);
        CALL flow_set_deadline('NOP_BAO_CAO_VA_PHIEU_THEO_DOI', NULL,  n + INTERVAL 3 DAY, n + INTERVAL 5 DAY, NULL);
    ELSEIF p_phase = 3 THEN
        CALL flow_set_deadline('SV_CHINH_SUA_NOP_LAI_DE_CUONG', NULL,  openS, n + INTERVAL 1 DAY, NULL);
        CALL flow_set_deadline('NOP_BAO_CAO_VA_PHIEU_THEO_DOI', NULL,  n + INTERVAL 1 DAY, n + INTERVAL 3 DAY, NULL);
    ELSE
        -- Pha >= 4: mốc đề cương đã đóng
        CALL flow_set_deadline('SV_CHINH_SUA_NOP_LAI_DE_CUONG', NULL,  pastS, pastE, NULL);
        IF p_phase = 4 THEN
            CALL flow_set_deadline('NOP_BAO_CAO_VA_PHIEU_THEO_DOI', NULL, openS, n + INTERVAL 1 DAY, NULL);
        ELSE
            CALL flow_set_deadline('NOP_BAO_CAO_VA_PHIEU_THEO_DOI', NULL, pastS, pastE, NULL);
        END IF;
    END IF;

    -- Mốc theo ngành AI01
    IF p_phase <= 4 THEN
        CALL flow_set_deadline('THANH_LAP_HOI_DONG',          'AI01', n + INTERVAL 6 DAY,  n + INTERVAL 7 DAY,  NULL);
        CALL flow_set_deadline('PHAN_CONG_GVPB',              'AI01', n + INTERVAL 6 DAY,  n + INTERVAL 7 DAY,  NULL);
        CALL flow_set_deadline('GVPB_NOP_BAN_MEM_NHAN_XET',   'AI01', n + INTERVAL 7 DAY,  n + INTERVAL 8 DAY,  NULL);
        CALL flow_set_deadline('TO_CHUC_HOI_DONG_BAO_VE',     'AI01', n + INTERVAL 10 DAY, n + INTERVAL 11 DAY, NULL);
        CALL flow_set_deadline('HOAN_THIEN_HO_SO_SAU_BAO_VE', 'AI01', n + INTERVAL 11 DAY, n + INTERVAL 13 DAY, NULL);
    ELSEIF p_phase = 5 THEN
        -- Hạn chấm phản biện đóng lúc 00:00 của (ngày bắt đầu bảo vệ - 2 ngày) -> để bảo vệ bắt đầu sau 3 ngày
        CALL flow_set_deadline('THANH_LAP_HOI_DONG',          'AI01', openS, n + INTERVAL 1 DAY, NULL);
        CALL flow_set_deadline('PHAN_CONG_GVPB',              'AI01', openS, n + INTERVAL 1 DAY, NULL);
        CALL flow_set_deadline('GVPB_NOP_BAN_MEM_NHAN_XET',   'AI01', openS, n + INTERVAL 1 DAY, NULL);
        CALL flow_set_deadline('TO_CHUC_HOI_DONG_BAO_VE',     'AI01', n + INTERVAL 3 DAY, n + INTERVAL 4 DAY, NULL);
        CALL flow_set_deadline('HOAN_THIEN_HO_SO_SAU_BAO_VE', 'AI01', n + INTERVAL 4 DAY, n + INTERVAL 6 DAY, NULL);
    ELSEIF p_phase = 6 THEN
        CALL flow_set_deadline('THANH_LAP_HOI_DONG',          'AI01', pastS, pastE, NULL);
        CALL flow_set_deadline('PHAN_CONG_GVPB',              'AI01', pastS, pastE, NULL);
        CALL flow_set_deadline('GVPB_NOP_BAN_MEM_NHAN_XET',   'AI01', pastS, pastE, NULL);
        CALL flow_set_deadline('TO_CHUC_HOI_DONG_BAO_VE',     'AI01', openS, n + INTERVAL 1 DAY, NULL);
        CALL flow_set_deadline('HOAN_THIEN_HO_SO_SAU_BAO_VE', 'AI01', n + INTERVAL 1 DAY, n + INTERVAL 3 DAY, NULL);
        -- Khung giờ bảo vệ của hội đồng phải chứa ca bảo vệ -> kéo về hôm nay
        UPDATE defense_council c JOIN major m ON m.id = c.major_id
        SET c.defense_start_time = openS, c.defense_end_time = n + INTERVAL 1 DAY
        WHERE m.code = 'AI01'
          AND c.semester_id = (SELECT id FROM semester WHERE status = 'ONGOING' ORDER BY id LIMIT 1);
    ELSE
        CALL flow_set_deadline('THANH_LAP_HOI_DONG',          'AI01', pastS, pastE, NULL);
        CALL flow_set_deadline('PHAN_CONG_GVPB',              'AI01', pastS, pastE, NULL);
        CALL flow_set_deadline('GVPB_NOP_BAN_MEM_NHAN_XET',   'AI01', pastS, pastE, NULL);
        CALL flow_set_deadline('TO_CHUC_HOI_DONG_BAO_VE',     'AI01', pastS, pastE, NULL);
        CALL flow_set_deadline('HOAN_THIEN_HO_SO_SAU_BAO_VE', 'AI01', openS, n + INTERVAL 1 DAY, NULL);
    END IF;

    SELECT dt.code, IFNULL(m.code, 'GLOBAL') AS pham_vi, sd.start_date, sd.end_date, sd.status
    FROM semester_deadlines sd
    JOIN deadline_templates dt ON dt.id = sd.template_id
    LEFT JOIN major m ON m.id = sd.major_id
    WHERE sd.semester_id = (SELECT id FROM semester WHERE status = 'ONGOING' ORDER BY id LIMIT 1)
      AND (sd.major_id IS NULL OR m.code = 'AI01')
    ORDER BY dt.stage, dt.order_index;
END$$

DELIMITER ;

-- Pha 0: mọi mốc ở tương lai (chỉ cần cho bước import)
CALL flow_phase(1);
