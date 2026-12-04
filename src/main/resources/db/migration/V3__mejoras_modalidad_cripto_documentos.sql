-- 1. Ampliar telefono en app_users para cifrado AES-GCM + IV
ALTER TABLE app_users
    MODIFY COLUMN phone VARCHAR(255) NOT NULL,
    ADD COLUMN phone_iv VARCHAR(64) NOT NULL DEFAULT '';

-- 2. Agregar modalidad (REGULAR / CEBA) y fechas opcionales de temporada a academic_offers
ALTER TABLE academic_offers
    ADD COLUMN modality VARCHAR(20) NOT NULL DEFAULT 'REGULAR' AFTER id,
  ADD COLUMN enrollment_open_date DATE NULL AFTER active,
  ADD COLUMN enrollment_close_date DATE NULL AFTER enrollment_open_date,
DROP INDEX uk_offer_grade_year_campus,
  ADD CONSTRAINT uk_offer_modality_grade_year_campus UNIQUE (modality, grade, school_year, campus);

-- 3. Ampliar DNI para cifrado AES-GCM, agregar hash de busqueda y direccion cifrada
ALTER TABLE school_applications
    MODIFY COLUMN student_document VARCHAR(255) NOT NULL,
    ADD COLUMN student_document_iv VARCHAR(64) NOT NULL DEFAULT '' AFTER student_document,
    ADD COLUMN student_document_hash VARCHAR(64) NOT NULL DEFAULT '' AFTER student_document_iv,
    ADD COLUMN address VARCHAR(255) NOT NULL DEFAULT '' AFTER birth_date,
    ADD COLUMN address_iv VARCHAR(64) NOT NULL DEFAULT '' AFTER address,
    ADD INDEX idx_application_doc_hash (student_document_hash);

-- 4. Tabla para documentacion de respaldo adjunta a la solicitud
CREATE TABLE application_documents (
                                       id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
                                       application_id VARCHAR(36) NOT NULL,
                                       doc_type VARCHAR(30) NOT NULL,
                                       original_filename VARCHAR(255) NOT NULL,
                                       stored_filename VARCHAR(255) NOT NULL,
                                       content_type VARCHAR(100) NOT NULL,
                                       file_size BIGINT NOT NULL,
                                       uploaded_at DATETIME(6) NOT NULL,
                                       CONSTRAINT fk_document_application FOREIGN KEY (application_id) REFERENCES school_applications(id) ON DELETE CASCADE,
                                       INDEX idx_document_application (application_id)
);