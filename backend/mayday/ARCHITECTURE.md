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

`GcsStorageService` uploads image bytes to a private Google Cloud Storage bucket using generated object names, deletes stored objects, and creates 15-minute signed read URLs. It enforces the 5 MiB limit and image content types. Bucket and credential configuration are external; see [GCS storage](docs/GCS_STORAGE.md). The storage component does not itself define HTTP routes or persistence mappings.

The Slide 8 image attachment API uses that storage service through
`ImageAttachmentController` and `ImageAttachmentService`. Persist only the
generated object key in `tepdinhkem.duong_dan_luu_tru`; create signed URLs for
response DTOs. Authorization is limited to the authenticated owner. Upload
context may include a medical record and/or question, and answer-image links
are validated against the answer owner, question and record. Deleting a link
removes only its mapping; deleting an attachment checks the lesion-photo
foreign key before deleting the row and GCS object.

Routes are `POST /api/v1/image-attachments/upload` (multipart `file` plus
optional `medical_record_id`, `question_id`, `media_type`, `category`, and
`description`; `media_type` defaults to `image` and the file MIME type is
validated independently), `GET /api/v1/image-attachments/user/{user_id}`,
`DELETE /api/v1/image-attachments/{id}`, `POST /api/v1/answer-images` (JSON
`answer_id`, `attachment_id`, and optional `option_value` up to 100 characters),
`GET /api/v1/answer-images/{answer_id}`, and `DELETE /api/v1/answer-images/{id}`.
The external `user_id` is the Mayday person ID (`ma_nguoi`); uploaded
attachments store the account ID (`ma_tai_khoan`) internally. Responses use
`ApiResponse`; creation uses code `1000` (HTTP 201 for POST). Shared response
codes are `1001` for database connection errors, `1002` for missing
parameters/files, `1003` for invalid parameter types or unsupported image
formats, `1004` for invalid values, `1006` for oversized files, `1007` for GCS
upload failures, `1009` for access denied, `1010` for duplicate links or
completed records, `9992` for missing resources, and `9999` for unexpected
errors.

The PostgreSQL change is a manual migration:
`database/migration_2026_12_28_08_33_34.sql`. It depends on the current main
schema and its `tepdinhkem`, `cauhoi`, `cautraloi`, `phieutraloi`, and
`anhchuptonthuong` tables. Apply it before deploying these APIs; production
continues to use `ddl-auto=validate`.
