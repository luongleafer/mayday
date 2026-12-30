# Clinic topology module

## Responsibilities

Requests flow through `controllers -> services -> repositories -> entities`.

- `controllers`: HTTP routes, request validation and response envelopes. Controllers do not handle SQL exceptions or implement business rules.
- `services`: use cases, parent lookup, duplicate checks and transaction boundaries. Delete operations return `void`; HTTP response bodies belong to controllers.
- `entities`: persistent state and explicit `updateDetails` operations. Database identities and relationships keep their existing mappings.
- `mappers/TopologyMapper`: converts entities into response snapshots within the service transaction, before lazy relationships become detached.
- `dto/requests` and `dto/responses`: API boundary objects. Response records are immutable; the branch JSON field remains `is_active` for compatibility.
- `exceptions`: translates application and persistence errors into the shared response format.
- `utils`: text normalization and database error classification.

Service classes use constructor injection. Separate service interfaces and generic CRUD base classes are intentionally omitted: there is only one implementation of each use case, and branch/department/room rules differ. Introduce an interface when a genuine alternative implementation or module boundary requires it.

## API compatibility

The 15 existing routes and `set/edit` method names are retained. Branch creation keeps HTTP 200 with code `1001`; department/room creation keeps HTTP 201. PUT requests update only non-null fields. An empty optional string clears its value; a missing or null field keeps it unchanged. Required strings cannot be blank.

Branch errors now use the same centralized contract as the other resources: HTTP 404 / `2001` for missing resources, HTTP 400 / `2003` for invalid input, HTTP 409 / `2005` for deletion blocked by a foreign key. This replaces the branch controller's previous local HTTP 400 handling.

## Persistence and tests

Production uses schema validation, never schema generation. Existing mappings are `chi_nhanh`, `khoaphong` and `phongkham`; confirm these against the deployed schema. No migration is included. Database foreign keys remain the final authority for deletion restrictions and concurrent writes.

Tests explicitly use isolated H2 databases and disable imported database credentials. They verify the HTTP workflow, validation and foreign key restrictions. They do not establish PostgreSQL server compatibility or the presence of future employee foreign keys.

## Image storage foundation

`GcsStorageService` uploads image bytes to a private Google Cloud Storage bucket using generated object names, deletes stored objects, and creates 15-minute signed read URLs. It enforces the 10 MiB limit and supported image content types. Bucket and credential configuration are external; see [GCS storage](docs/GCS_STORAGE.md). The storage component does not itself define HTTP routes or persistence mappings.

The Slide 8 image attachment API uses that storage service through
`ImageAttachmentController` and `ImageAttachmentService`. Persist only the
generated object key in `tepdinhkem.duong_dan_luu_tru`; response DTOs include a
signed URL, its typed `file_url_expires_at` timestamp, `is_voided`, and
`void_reason`. Clinical-image policy (2026-12-31, team-lead decision reversing the 2026-12-30 doctor-write policy): patients write their own clinical images; doctors are view-only in all statuses. Patients may upload/link/unlink/delete/void while the medical record is `pending` (pre-visit form editing) and, for lesion tracking and uploads, while `in_progress`; `completed`/`cancelled` records are read-only (`1004` for upload/delete/lesion writes, `403/1009` for answer-image changes and void). Form/answer images are editable only pre-session (`pending`/`draft`); once the visit is underway/finished they are view-only — session-granular editing inside `in_progress` is a deferred future refinement. Doctors assigned to the record may read non-voided attachments/answer images/lesion data in all statuses (answer images require an exact session+record match when both are present, record-level when the answer has no session, session-level when it has no record; the attachment library is scoped to records the doctor is assigned to), but all writes (upload/link/unlink/delete/void/lesion CRUD) are denied `403/1009`. Admins/receptionists have no clinical-image access, including reads. Voiding is by the patient owner with a mandatory reason (`POST /api/v1/image-attachments/{id}/void`, body `{reason}`; lesion photos: `POST /api/v1/lesion-photos/{id}/void`, DELETE lesion photo with `reason` param also voids). Existing image files are never edited/replaced: upload a new attachment/photo and void the old one. Voided images are hidden from library/answer/
lesion lists and cannot be linked or reused as lesion photos. Attachment
ownership is checked by account ID while the external user ID and JWT subject
are person IDs. Doctor answer-image access requires an exact match
(`existsByMaPhienKhamAndMaHoSoAndMaBacSi`) when the answer has both a session
and a medical record, record-level (`existsByMaHoSoAndMaBacSi`) when it has no
session, and session-level when it has no medical record. The doctor attachment
library keeps the patient-wide assignment check as an outer gate but only
returns attachments whose record the doctor is assigned to (attachments with
no record are excluded for doctors). Batch and single answer linking lock the answer row in a
transaction before checking the shared ten-image limit; a failed batch rolls
back all of its mappings. Removing an answer link leaves its attachment intact;
attachment deletion checks the lesion-photo foreign key and deletes the GCS
object only after its database row commits.

Routes: `POST /api/v1/image-attachments/upload` (multipart `file` plus
`patient_id` — optional for patients (must equal their own person ID if present) — and optional `medical_record_id`,
`question_id`, `media_type`, `category`, `description`),
`GET /api/v1/image-attachments/user/{user_id}`,
`DELETE /api/v1/image-attachments/{id}` (hard delete of an unused attachment),
`POST /api/v1/image-attachments/{id}/void` (body `{reason}`),
`POST /api/v1/answer-images` (link; `answer_id`, `attachment_id`, optional
`option_value`), `POST /api/v1/answer-images/batch` (link batch),
`GET /api/v1/answer-images/{answer_id}` (list answer images),
`DELETE /api/v1/answer-images/{id}` (unlink), and
`POST /api/v1/lesion-photos/{id}/void` (void endpoint; DELETE lesion photo
also voids).
Error codes: `1002` missing void reason (and other missing
parameters), `1004` invalid values, voided attachments, or uploads/links/deletes to closed records, `1006` file over 10 MiB, `1007` file/GCS failures, `1008` ten-image
answer limit, `1009` denied access, `1010` already linked / already voided,
`9992` not found (attachments/answers/users/records).

The PostgreSQL change is a manual migration:
`database/migration_2026_12_28_08_33_34.sql`. It depends on the current main
schema and its `tepdinhkem`, `cauhoi`, `cautraloi`, `phieutraloi`, and
`anhchuptonthuong` tables. Apply it before deploying these APIs; production
continues to use `ddl-auto=validate`.
