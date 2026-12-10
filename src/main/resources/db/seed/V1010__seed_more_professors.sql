-- ============================================================
-- V1010 (dev seed): more professors
--
-- Six professors, one per teaching area. V1011 gives them the courses of
-- their area (the new ones and the existing ones without appeals), so
-- prof.bianchi and prof.verdi keep the courses that already have appeals.
-- Password of every account: UniJourney2026! (as in V1008).
-- Roles go straight to auth.user_roles (auth.users.role is legacy, see V11).
-- ============================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE FUNCTION pg_temp.seed_account(
    p_id uuid, p_username text, p_first_name text, p_last_name text, p_dob date,
    p_tax_code text, p_phone text, p_street text, p_city text, p_zip_code text, p_role text
) RETURNS void LANGUAGE plpgsql AS $$
DECLARE
    v_password text := crypt('UniJourney2026!', gen_salt('bf', 12));
BEGIN
    INSERT INTO auth.users (id, username, first_name, last_name, dob, tax_code, phone,
                            street, city, country, zip_code, deleted, created_at, updated_at, version)
    VALUES (p_id, p_username, p_first_name, p_last_name, p_dob, p_tax_code, p_phone,
            p_street, p_city, 'Italy', p_zip_code, false, NOW(), NOW(), 0)
    ON CONFLICT DO NOTHING;

    -- the account may already exist (username or tax code taken): seed nothing more
    IF NOT EXISTS (SELECT 1 FROM auth.users WHERE id = p_id) THEN
        RETURN;
    END IF;

    INSERT INTO auth.user_roles (user_id, role) VALUES (p_id, p_role) ON CONFLICT DO NOTHING;

    INSERT INTO auth.credentials (user_id, password, enabled, locked, credentials_expiration_date,
                                  failed_login_attempts, last_failed_login)
    VALUES (p_id, v_password, true, false, '2090-01-01', 0, NULL)
    ON CONFLICT DO NOTHING;

    INSERT INTO auth.password_history (credentials, encoded_password, changed_at)
    SELECT p_id, c.password, NOW()
    FROM auth.credentials c
    WHERE c.user_id = p_id
      AND NOT EXISTS (SELECT 1 FROM auth.password_history ph WHERE ph.credentials = p_id);
END;
$$;

CREATE FUNCTION pg_temp.seed_professor(p_id uuid, p_code text) RETURNS void LANGUAGE sql AS $$
    INSERT INTO people.professors (id, professor_code)
    SELECT p_id, p_code
    WHERE EXISTS (SELECT 1 FROM auth.user_roles WHERE user_id = p_id AND role = 'PROFESSOR')
    ON CONFLICT DO NOTHING;
$$;

-- Mathematics, physics and basic sciences
SELECT pg_temp.seed_account('66666666-0000-4000-8000-000000000001', 'giulia.ferri@unijourney.test',
    'Giulia', 'Ferri', '1972-02-11', 'FRRGLI72B51F205Q', '+390245678901',
    'Via Solferino 14', 'Milano', '20121', 'PROFESSOR');
SELECT pg_temp.seed_professor('66666666-0000-4000-8000-000000000001', 'GF31KL07');

-- Computer engineering
SELECT pg_temp.seed_account('66666666-0000-4000-8000-000000000002', 'marco.esposito@unijourney.test',
    'Marco', 'Esposito', '1981-09-03', 'SPSMRC81P03F839T', '+390817654321',
    'Via Toledo 210', 'Napoli', '80134', 'PROFESSOR');
SELECT pg_temp.seed_professor('66666666-0000-4000-8000-000000000002', 'ME42NB18');

-- Civil, building and environmental engineering
SELECT pg_temp.seed_account('66666666-0000-4000-8000-000000000003', 'chiara.colombo@unijourney.test',
    'Chiara', 'Colombo', '1976-06-25', 'CLMCHR76H65A794N', '+390351234567',
    'Via XX Settembre 8', 'Bergamo', '24122', 'PROFESSOR');
SELECT pg_temp.seed_professor('66666666-0000-4000-8000-000000000003', 'CC53PR29');

-- Electrical, electronic, telecommunications and automation engineering
SELECT pg_temp.seed_account('66666666-0000-4000-8000-000000000004', 'davide.ricci@unijourney.test',
    'Davide', 'Ricci', '1979-12-01', 'RCCDVD79T01A944K', '+390512345678',
    'Via dell''Indipendenza 45', 'Bologna', '40121', 'PROFESSOR');
SELECT pg_temp.seed_professor('66666666-0000-4000-8000-000000000004', 'DR64ST30');

-- Biomedical, medical systems and chemical engineering
SELECT pg_temp.seed_account('66666666-0000-4000-8000-000000000005', 'elena.marino@unijourney.test',
    'Elena', 'Marino', '1983-04-17', 'MRNLNE83D57G273H', '+390916543210',
    'Via Libertà 102', 'Palermo', '90143', 'PROFESSOR');
SELECT pg_temp.seed_professor('66666666-0000-4000-8000-000000000005', 'EM75UV41');

-- Mechanical, aerospace and management engineering
SELECT pg_temp.seed_account('66666666-0000-4000-8000-000000000006', 'paolo.greco@unijourney.test',
    'Paolo', 'Greco', '1970-08-29', 'GRCPLA70M29L219D', '+390119876543',
    'Corso Francia 77', 'Torino', '10138', 'PROFESSOR');
SELECT pg_temp.seed_professor('66666666-0000-4000-8000-000000000006', 'PG86WX52');
