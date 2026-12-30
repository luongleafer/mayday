# Google Cloud Storage

The backend storage component uses a private GCS bucket for image objects. Configure the bucket with `mayday.storage.gcs.bucket`, `MAYDAY_STORAGE_GCS_BUCKET`, or the legacy `GCS_BUCKET_NAME` environment variable (the local fallback is `mayday-bucket`). Authenticate through Google Application Default Credentials (for example, `GOOGLE_APPLICATION_CREDENTIALS` pointing to a service-account key stored outside this repository, or workload identity). Do not commit credentials.

Keep the bucket private and use uniform bucket-level access; do not make objects public. The storage component creates server-generated `images/<UUID>` object names and accepts PNG, JPEG, GIF, or BMP raster images up to 10 MiB. It checks both the declared MIME type and decoded image format, and rejects images exceeding 8,192 pixels on either side or 12 million total pixels before decoding. Deleting an object GCS reports as absent is an idempotent no-op. The HTTP multipart request limit is 11 MiB so a maximum-sized file fits with multipart overhead.

The component creates V4 signed read URLs that expire after 15 minutes. Responses include `file_url_expires_at`, an `OffsetDateTime` derived from the signed URL's expiry parameters. The ADC credential must support service-account signing (for example, service-account credentials or keyless impersonation with permission to call IAM `signBlob`). Signing failures propagate as unexpected API errors; there is no public-object fallback.

The Slide 8 upload API is implemented by `ImageAttachmentService` and persists
the generated object key—not a signed URL—in `tepdinhkem.duong_dan_luu_tru`.
Unsupported or malformed image types return the shared enum response code
`1003`; GCS upload failures return `1007`. Signed URL and other unexpected
storage failures return `9999`. The service registers GCS cleanup for
transaction rollback, so a failed database commit does not intentionally leave
an uploaded object behind. If rollback cleanup itself fails, it is logged
without replacing the database failure; that leftover object also requires
operational reconciliation.

Attachment deletion removes the database row in a transaction and deletes the
GCS object after commit. If GCS deletion fails after the row is committed, the
API surfaces an error and logs the attachment ID/object key; the object is an
orphan and requires operational reconciliation (retry deletion or remove it
after verifying that no database row references it). This is an unavoidable
cross-system failure window; database rollback is not attempted after commit.

HEIC/WebP decoding and EXIF orientation normalization, thumbnails/dimensions
metadata, and direct-to-GCS upload are deferred. They require explicit codec
dependencies, deployment support, and API/storage contract decisions; the
current allowlist and upload flow therefore remain unchanged.

Clinical-image permissions (2026-12-31, team-lead decision): only the patient owner may upload/link/unlink/hard-delete/void their images. Uploads and lesion writes are allowed while the record is `pending` or `in_progress`; form/answer-image link/unlink is allowed only pre-session (`pending`/`draft`); `completed`/`cancelled` records are read-only. Doctors are view-only in all statuses (answer images: exact session+record match when both are present, record-level when the answer has no session, session-level when it has no record; the attachment library is scoped to records the doctor is assigned to and excludes record-less attachments); doctor writes return `403/1009`. Admins/receptionists have no clinical-image access. Voiding by the patient owner requires a mandatory reason (`POST /api/v1/image-attachments/{id}/void`); voiding keeps the row/GCS object with reason/person/time (migration `database/migration_2026_12_30_23_30_00_void_clinical_images.sql`). Session-granular editing inside `in_progress` is deferred. Existing files are never edited/replaced — upload a new attachment and void the old one.
