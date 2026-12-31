-- ============================================================
-- V1028 (dev seed): contacts of the made-up university. The names use the reserved .test domain, the telephone number
-- does not exist. Nothing is touched when somebody has already written the profile (version > 0).
-- ============================================================

UPDATE academic.institution
SET address = 'Via degli Esempi 1, 70100 Bari',
    phone = '+39 080 000 0000',
    email = 'segreteria@unijourney.test',
    website = 'https://www.unijourney.test'
WHERE version = 0;
