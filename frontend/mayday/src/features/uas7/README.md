# UAS7 UI / feature/uas7

Source: UAS7Controller, UAS7CreateRequestDto, UAS7EligibilityData, UAS7ScoreItemDto and UAS7Service at commit 62287f2.

| UI | HTTP API (base URL defaults to /api) | Contract |
| --- | --- | --- |
| Patient eligibility /uas7 | GET /api/v1/uas7-scores/eligibility | code 1000, data.eligible is a string; medical_record_id from the active record |
| Daily score /uas7/new | POST /api/v1/uas7-scores | string medical_record_id, score_date YYYY-MM-DD, iss7 and hss7 (0–3); code 1001; data is an array |
| Doctor/admin history /uas7/patient/:id | GET /api/v1/uas7-scores/patient/:id | code 1000; data is an array; each row has score_date, iss7, hss7, daily_score |

- Patient identity comes from the bearer token for eligibility and creation; it is never entered in the patient form. Clinicians explicitly select a patient id for history.
- UI role policy: patients view eligibility and create their own score; doctor/admin view history. Backend authorization remains the backend's responsibility; current SecurityConfig permits every request, so clinical record scoping is not established by UI guards.
- No weekly score, medical severity classification, edit, or delete flow is invented. There are no corresponding endpoints. Daily totals are labeled out of 6.
- Optional note is omitted: the service echoes note on creation but does not persist it; history always returns null.
- Business errors 2006, 5002, 5003, 5004, 4001, 3007 and HTTP failures are surfaced, including errors with a 2xx HTTP status. 401 invokes the existing expiry handler. Requests are aborted on unmount and duplicate clicks are blocked.
- Dashboard counts use total_records from the paginated patient endpoint, and full array sizes for branches/departments/rooms. There is no doctor count endpoint and medical_records/all has no total count; both remain unavailable instead of using a first page as a total.
- Existing frontend was carried from feat/frontend; the pre-switch dashboard stash remains available. The UI now lives on feat/ui-uas7. Backend files were not changed.

## Delivery checks

- Client tests: `node --test tests/uas7.test.mjs tests/access.test.mjs` (8 passed).
- ESLint and Vite production build passed.
- Browser fixture checks: eligible patient, ineligible patient, daily submit success, duplicate date error, doctor history, missing patient, empty history, date filter through keyboard, 1440px desktop and 390px mobile (no document overflow).
- Development fixtures in src/previews/uas7.jsx are separate from the production API client. They do not send requests or create clinical records. Open /uas7-preview.html?role=patient or ?role=doctor.
- Work is on feat/ui-uas7, based on origin/feature/uas7. No backend source or backend configuration changed.
