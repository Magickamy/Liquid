import { test } from "node:test";
import assert from "node:assert/strict";
import { DatabaseSync } from "node:sqlite";
import { readFileSync } from "node:fs";

test("cleanup drops settings and keeps the ten newest entries per field", () => {
  const db = new DatabaseSync(":memory:");
  const sql = (name: string) => readFileSync(new URL(`../migrations/${name}`, import.meta.url), "utf8");
  db.exec(sql("0001_init.sql"));
  const insert = db.prepare(
    "INSERT INTO entities(user_id,module,kind,entity_id,seq,hlc,device_id,payload) VALUES ('u',?,?,?,?,?,'d',?)");
  for (let i = 1; i <= 15; i++) {
    for (const type of ["movie", "series"]) {
      insert.run("video", "progress", `${type}:${i}`, i, String(i), JSON.stringify({ type, updated_at: i }));
    }
  }
  insert.run("prefs", "setting", "theme", 99, "99", "{}");
  insert.run("video", "favorite", "movie:1", 100, "100", "{}");
  db.exec(sql("0003_drop_settings_and_old_history.sql"));
  const rows = db.prepare("SELECT entity_id FROM entities").all().map((r) => r.entity_id);
  assert.equal(rows.length, 21);
  assert.ok(!rows.includes("theme") && !rows.includes("movie:5") && rows.includes("movie:6"));
});
