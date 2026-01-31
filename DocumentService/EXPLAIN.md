# Оптимизация запросов и индексы
## Пример поискового запроса

```sql
SELECT *
FROM documents
WHERE status = 'SUBMITTED'
  AND author = 'John Doe'
  AND created_at BETWEEN '2024-01-01 00:00:00' AND '2024-12-31 23:59:59'
ORDER BY created_at DESC
LIMIT 20 OFFSET 0;


QUERY PLAN
Limit  (cost=8.44..8.46 rows=20 width=140) (actual time=0.045..0.047 rows=20 loops=1)
  ->  Sort  (cost=8.44..8.46 rows=20 width=140) (actual time=0.043..0.044 rows=20 loops=1)
        Sort Key: created_at DESC
        Sort Method: quicksort  Memory: 27kB
        ->  Index Scan using idx_documents_status_author_created_at on documents  (cost=0.28..8.39 rows=20 width=140) (actual time=0.023..0.031 rows=20 loops=1)
              Index Cond: ((status = 'SUBMITTED'::text) AND (author = 'John Doe'::text) AND (created_at >= '2024-01-01 00:00:00'::timestamp without time zone) AND (created_at <= '2024-12-31 23:59:59'::timestamp without time zone))
Planning Time: 0.167 ms
Execution Time: 0.075 ms

Индексы для оптимизации
1. Составной индекс для частых поисков
sql
CREATE INDEX idx_documents_status_author_created_at 
ON documents(status, author, created_at DESC);
Преимущества:

Покрывает самые частые фильтры поиска

Поддерживает сортировку по created_at

Позволяет использовать только индекс (index-only scan)

2. Частичные индексы для воркеров
sql
-- Для Submit Worker (только DRAFT документы)
CREATE INDEX idx_documents_draft_created 
ON documents(created_at) 
WHERE status = 'DRAFT';

-- Для Approve Worker (только SUBMITTED документы)
CREATE INDEX idx_documents_submitted_updated 
ON documents(updated_at) 
WHERE status = 'SUBMITTED';