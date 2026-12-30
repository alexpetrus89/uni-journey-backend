-- ============================================================
-- V1022 (dev seed): prerequisites of INGEGNERIA GESTIONALE
--
-- From the regolamento of the Politecnico di Bari for that degree course, which strongly recommends them; here they
-- are binding, to have something to see. "metodi di rappresentazione tecnica" before "tecnologia
-- meccanica e dei materiali" is left out: in this catalogue it is taught later. The regolamenti of the
-- other three degree courses of V1015 have none.
-- ============================================================

INSERT INTO academic.course_prerequisites (degree_course_id, course_id, prerequisite_id)
SELECT dc.id, c.id, p.id
FROM (VALUES
    ('metodi di ottimizzazione', 'analisi matematica'),
    ('principi di ingegneria elettrica', 'fisica generale'),
    ('fluidodinamica e sistemi energetici', 'analisi matematica'),
    ('fluidodinamica e sistemi energetici', 'geometria ed algebra'),
    ('fluidodinamica e sistemi energetici', 'fisica generale'),
    ('tecnologia meccanica e dei materiali', 'analisi matematica'),
    ('tecnologia meccanica e dei materiali', 'geometria ed algebra'),
    ('tecnologia meccanica e dei materiali', 'chimica'),
    ('elementi di meccanica delle macchine e scienza delle costruzioni', 'analisi matematica'),
    ('elementi di meccanica delle macchine e scienza delle costruzioni', 'geometria ed algebra'),
    ('elementi di meccanica delle macchine e scienza delle costruzioni', 'fisica generale'),
    ('progettazione, qualità e sostenibilità dei processi produttivi', 'tecnologia meccanica e dei materiali'),
    ('progettazione, qualità e sostenibilità dei processi produttivi', 'probabilità e statistica'),
    ('impianti industriali e sicurezza del lavoro', 'metodi di ottimizzazione'),
    ('impianti industriali e sicurezza del lavoro', 'economia ed organizzazione aziendale'),
    ('impianti industriali e sicurezza del lavoro', 'tecnologia meccanica e dei materiali'),
    ('gestione dell''impresa e dei progetti', 'economia ed organizzazione aziendale')
) AS v(course, prerequisite)
JOIN academic.degree_courses dc ON dc.name = 'INGEGNERIA GESTIONALE'
JOIN academic.courses c ON c.degree_course_id = dc.id AND c.name = v.course
JOIN academic.courses p ON p.degree_course_id = dc.id AND p.name = v.prerequisite;

-- the ordinary admin of the seed (V1018) sees the panel, like the other ones that change nothing of the server
INSERT INTO people.admin_permissions (admin_id, permission)
SELECT id, 'PREREQUISITES' FROM people.admins
WHERE id = 'adadadad-0000-4000-8000-000000000001' AND NOT super_admin
ON CONFLICT DO NOTHING;
