-- One-time cleanup of data stored before settings stopped syncing and history was capped.
-- Export a backup first. The worker also applies the same rules to each account as it syncs.
DELETE FROM entities WHERE module='prefs';
DELETE FROM entities WHERE rowid IN (SELECT rowid FROM (SELECT rowid, ROW_NUMBER() OVER (
  PARTITION BY user_id, module, kind, deleted, COALESCE(
    json_extract(CASE WHEN json_valid(payload) THEN payload ELSE '{}' END,'$.type'),
    json_extract(CASE WHEN json_valid(payload) THEN payload ELSE '{}' END,'$.content_type'), '')
  ORDER BY COALESCE(
    json_extract(CASE WHEN json_valid(payload) THEN payload ELSE '{}' END,'$.updated_at'),
    json_extract(CASE WHEN json_valid(payload) THEN payload ELSE '{}' END,'$.watched_at'),
    json_extract(CASE WHEN json_valid(payload) THEN payload ELSE '{}' END,'$.created_at'), 0) DESC, hlc DESC
) AS position FROM entities WHERE (module='video' AND kind IN ('progress','watched'))
  OR (module='podcast' AND kind IN ('episode_state','listen_event'))) WHERE position>10);
