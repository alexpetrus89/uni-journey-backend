-- =====================================================
-- V8: Seed study plans
-- =====================================================

INSERT INTO study.study_plans (
    study_plan_id,
    version,
    ordering
)
VALUES
    (
        'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa',
        NULL,
        'ORD270'
    ),
    (
        'bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb',
        NULL,
        'ORD270'
    )
ON CONFLICT (study_plan_id) DO NOTHING;