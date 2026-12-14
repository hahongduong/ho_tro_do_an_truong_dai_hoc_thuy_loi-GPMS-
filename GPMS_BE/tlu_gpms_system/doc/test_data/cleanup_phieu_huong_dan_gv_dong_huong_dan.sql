-- =====================================================================
-- Xóa phiếu chấm hướng dẫn (ADVISOR) không phải của GVHD chính
-- (nghiệp vụ mới: GV đồng hướng dẫn không được chấm điểm hướng dẫn).
-- Sau khi xóa, điểm hướng dẫn (thesis_score.advisor_score) = round1(tổng phiếu đã nộp của GVHD chính),
-- GVHD chính chưa nộp thì để NULL.
-- KHÔNG thể hoàn tác: chạy BƯỚC 1 và xem kết quả trước khi chạy BƯỚC 2.
-- =====================================================================

-- ---------- BƯỚC 1: KIỂM TRA ----------

-- 1a. Các phiếu sẽ bị xóa
SELECT es.id AS sheet_id, es.thesis_topic_id, es.evaluator_id, tt.lecturer_id, tt.co_lecturer_id,
       es.status, es.total_score
FROM evaluation_sheet es
JOIN thesis_topic tt ON tt.id = es.thesis_topic_id
WHERE es.type = 'ADVISOR'
  AND (tt.lecturer_id IS NULL OR es.evaluator_id <> tt.lecturer_id);

-- 1b. Đề tài bị ảnh hưởng đã có điểm Tổng kết chưa.
--     Nếu có dòng → sau BƯỚC 2 cần xét lại điểm bảo vệ (nộp lại phiếu GVHD chính trên app
--     sẽ gọi recalculateByTopicId), hoặc báo lại trước khi xóa.
SELECT ts.thesis_topic_id, ts.advisor_score, ts.council_score, ts.final_score
FROM thesis_score ts
WHERE ts.final_score IS NOT NULL
  AND ts.thesis_topic_id IN (
      SELECT es.thesis_topic_id
      FROM evaluation_sheet es
      JOIN thesis_topic tt ON tt.id = es.thesis_topic_id
      WHERE es.type = 'ADVISOR'
        AND (tt.lecturer_id IS NULL OR es.evaluator_id <> tt.lecturer_id));

-- ---------- BƯỚC 2: XÓA VÀ TÍNH LẠI ĐIỂM HƯỚNG DẪN ----------

START TRANSACTION;

-- Ghi nhớ đề tài bị ảnh hưởng để tính lại điểm hướng dẫn
CREATE TEMPORARY TABLE tmp_affected_topic AS
SELECT DISTINCT es.thesis_topic_id
FROM evaluation_sheet es
JOIN thesis_topic tt ON tt.id = es.thesis_topic_id
WHERE es.type = 'ADVISOR'
  AND (tt.lecturer_id IS NULL OR es.evaluator_id <> tt.lecturer_id);

-- Điểm tiêu chí của các phiếu đó
DELETE ed FROM evaluation_detail ed
JOIN evaluation_sheet es ON es.id = ed.sheet_id
JOIN thesis_topic tt ON tt.id = es.thesis_topic_id
WHERE es.type = 'ADVISOR'
  AND (tt.lecturer_id IS NULL OR es.evaluator_id <> tt.lecturer_id);

-- Các phiếu
DELETE es FROM evaluation_sheet es
JOIN thesis_topic tt ON tt.id = es.thesis_topic_id
WHERE es.type = 'ADVISOR'
  AND (tt.lecturer_id IS NULL OR es.evaluator_id <> tt.lecturer_id);

-- Điểm hướng dẫn = round1(tổng phiếu đã nộp của GVHD chính), chưa nộp thì NULL
UPDATE thesis_score ts
JOIN tmp_affected_topic a ON a.thesis_topic_id = ts.thesis_topic_id
LEFT JOIN thesis_topic tt ON tt.id = ts.thesis_topic_id
LEFT JOIN evaluation_sheet es ON es.thesis_topic_id = ts.thesis_topic_id
    AND es.type = 'ADVISOR'
    AND es.evaluator_id = tt.lecturer_id
    AND es.status = 'SUBMITTED'
SET ts.advisor_score = ROUND(es.total_score, 1),
    ts.updated_at    = NOW();

DROP TEMPORARY TABLE tmp_affected_topic;

-- Kiểm tra lại: không còn phiếu ADVISOR nào của người không phải GVHD chính (mong đợi 0)
SELECT COUNT(*) AS remaining
FROM evaluation_sheet es
JOIN thesis_topic tt ON tt.id = es.thesis_topic_id
WHERE es.type = 'ADVISOR'
  AND (tt.lecturer_id IS NULL OR es.evaluator_id <> tt.lecturer_id);

COMMIT;
