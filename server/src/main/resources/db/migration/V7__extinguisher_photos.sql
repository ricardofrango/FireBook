-- Extinguisher photos (MVP-005, REQUIREMENTS section 4.4): one of the equipment and one of where it is. The image is
-- in the file storage (a bucket, or a local folder in dev) under storage_key. Replacing or deleting a photo keeps
-- its row and image, with when and by whom it was removed, so the history is not lost.

CREATE TABLE extinguisher_photos (
    id              UUID PRIMARY KEY,
    extinguisher_id UUID        NOT NULL REFERENCES extinguishers (id),
    kind            TEXT        NOT NULL CHECK (kind IN ('equipment', 'location')),
    storage_key     TEXT        NOT NULL UNIQUE,
    content_type    TEXT        NOT NULL CHECK (content_type IN ('image/jpeg', 'image/png', 'image/webp')),
    size_bytes      BIGINT      NOT NULL CHECK (size_bytes > 0),
    uploaded_at     TIMESTAMPTZ NOT NULL,
    uploaded_by     UUID        NOT NULL REFERENCES users (id),
    removed_at      TIMESTAMPTZ,
    removed_by      UUID REFERENCES users (id),
    CHECK ((removed_at IS NULL) = (removed_by IS NULL))
);

-- At most one current photo of each kind
CREATE UNIQUE INDEX extinguisher_photos_current_key ON extinguisher_photos (extinguisher_id, kind) WHERE removed_at IS NULL;
