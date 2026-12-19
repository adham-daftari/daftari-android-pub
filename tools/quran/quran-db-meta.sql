-- quran.db — ترخيص: إشعار تنزيل + إزالة النسخة المطبَّعة المخزَّنة
-- الشرط الثالث: "This copyright notice shall be included in all verbatim copies of the text,
-- and shall be reproduced appropriately in all files derived from or containing substantial portion of this text."
-- الشرط الثاني: "but CHANGING IT IS NOT ALLOWED."

BEGIN;

CREATE TABLE IF NOT EXISTS meta (
  key   TEXT PRIMARY KEY,
  value TEXT NOT NULL
);

INSERT OR REPLACE INTO meta(key,value) VALUES ('tanzil_copyright', '# PLEASE DO NOT REMOVE OR CHANGE THIS COPYRIGHT BLOCK
#====================================================================
#
#  Tanzil Quran Text (Uthmani, Version 1.1)
#  Copyright (C) 2007-2026 Tanzil Project
#  License: Creative Commons Attribution 3.0
#
#  This copy of the Quran text is carefully produced, highly 
#  verified and continuously monitored by a group of specialists 
#  at Tanzil Project.
#
#  TERMS OF USE:
#
#  - Permission is granted to copy and distribute verbatim copies 
#    of this text, but CHANGING IT IS NOT ALLOWED.
#
#  - This Quran text can be used in any website or application, 
#    provided that its source (Tanzil Project) is clearly indicated, 
#    and a link is made to tanzil.net to enable users to keep
#    track of changes.
#
#  - This copyright notice shall be included in all verbatim copies 
#    of the text, and shall be reproduced appropriately in all files 
#    derived from or containing substantial portion of this text.
#
#  Please check updates at: http://tanzil.net/updates/
#
#====================================================================');

INSERT OR REPLACE INTO meta(key,value) VALUES ('tanzil_source_url', 'https://tanzil.net');
INSERT OR REPLACE INTO meta(key,value) VALUES ('tanzil_licence_url', 'https://tanzil.net/docs/text_license');
INSERT OR REPLACE INTO meta(key,value) VALUES ('tanzil_version', 'Uthmani, Version 1.1');
INSERT OR REPLACE INTO meta(key,value) VALUES ('tanzil_file_sha256', '4b91f9e6e8ac645d039e4ed85b3be492e795232a31cd22d668ac58238722e26f');

-- إزالة النسخة المطبَّعة من سكيما القاعدة (تُحسب في الذاكرة وقت التشغيل).
-- SQLite قبل 3.35 ما بيعرفش DROP COLUMN: أعد بناء الجدول.
-- 1) شوف السكيما:
--    SELECT sql FROM sqlite_master WHERE name='ayahs';
-- 2) لو الأعمدة معروفة، أنشئ الجدول من غير search_loose وانسخ البيانات ثم:
--    DROP TABLE ayahs; ALTER TABLE ayahs_new RENAME TO ayahs;
-- 3) تأكد إن مفيش أي استعلام بيعتمد على العمود:
--    SELECT name, sql FROM sqlite_master WHERE sql LIKE '%search_loose%';

COMMIT;
