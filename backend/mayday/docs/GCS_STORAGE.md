# Google Cloud Storage

The backend storage component uses a private GCS bucket for image objects. Configure the required bucket externally with `mayday.storage.gcs.bucket` or the equivalent `MAYDAY_STORAGE_GCS_BUCKET` environment variable. Authenticate through Google Application Default Credentials (for example, `GOOGLE_APPLICATION_CREDENTIALS` pointing to a service-account key stored outside this repository, or workload identity). Do not commit credentials.

Keep the bucket private and use uniform bucket-level access; do not make objects public. The storage component creates server-generated `images/<UUID>` object names and accepts PNG, JPEG, GIF, or BMP raster images up to 5 MiB. It checks both the declared MIME type and decoded image format, and rejects images exceeding 8,192 pixels on either side or 12 million total pixels before decoding. Deleting an object GCS reports as absent is an idempotent no-op.

The component creates V4 signed read URLs that expire after 15 minutes. The ADC credential must support service-account signing (for example, service-account credentials or keyless impersonation with permission to call IAM `signBlob`). Signing failures propagate to the caller; there is no public-object fallback.

The Slide 8 upload API is implemented by `ImageAttachmentService` and persists
the generated object key—not a signed URL—in `tepdinhkem.duong_dan_luu_tru`.
Unsupported image MIME types return response code `1003`; GCS upload failures
return `1007`. Signed URL and other unexpected storage failures return `9999`.
The service registers GCS cleanup for transaction rollback, so a failed
database commit does not intentionally leave an uploaded object behind. If
rollback cleanup itself fails, it is logged without replacing the database
failure; that leftover object also requires operational reconciliation.

Attachment deletion removes the database row in a transaction and deletes the
GCS object after commit. If GCS deletion fails after the row is committed, the
API surfaces an error and logs the attachment ID/object key; the object is an
orphan and requires operational reconciliation (retry deletion or remove it
after verifying that no database row references it). This is an unavoidable
cross-system failure window; database rollback is not attempted after commit.
