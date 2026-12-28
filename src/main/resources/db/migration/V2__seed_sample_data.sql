-- Sample seed dataset so the application is immediately searchable and demonstrable.
-- Safe and deterministic UUIDs avoid duplicating records across restarts.

INSERT INTO skills (id, name) VALUES
    ('10000000-0000-0000-0000-000000000001', 'java'),
    ('10000000-0000-0000-0000-000000000002', 'spring boot'),
    ('10000000-0000-0000-0000-000000000003', 'postgresql'),
    ('10000000-0000-0000-0000-000000000004', 'aws'),
    ('10000000-0000-0000-0000-000000000005', 'docker'),
    ('10000000-0000-0000-0000-000000000006', 'kubernetes'),
    ('10000000-0000-0000-0000-000000000007', 'react'),
    ('10000000-0000-0000-0000-000000000008', 'typescript'),
    ('10000000-0000-0000-0000-000000000009', 'vue.js'),
    ('10000000-0000-0000-0000-000000000010', 'mysql'),
    ('10000000-0000-0000-0000-000000000011', 'redis'),
    ('10000000-0000-0000-0000-000000000012', 'kafka'),
    ('10000000-0000-0000-0000-000000000013', 'microservices'),
    ('10000000-0000-0000-0000-000000000014', 'python'),
    ('10000000-0000-0000-0000-000000000015', 'graphql'),
    ('10000000-0000-0000-0000-000000000016', 'mongodb'),
    ('10000000-0000-0000-0000-000000000017', 'terraform'),
    ('10000000-0000-0000-0000-000000000018', 'ci/cd');

INSERT INTO candidates (
    id, first_name, last_name, email, phone, current_title, current_company, location,
    years_of_experience, expected_salary, currency, status, source, linkedin_url, resume_url,
    summary, version, created_at, updated_at, deleted_at, deleted_epoch
) VALUES
    ('20000000-0000-0000-0000-000000000001', 'Aarav', 'Mehta', 'aarav.mehta@example.com', '+91-9876543210',
     'Senior Backend Engineer', 'FinScale Labs', 'Bengaluru, India', 6.5, 42000.00, 'USD', 'INTERVIEW', 'LINKEDIN',
     'https://linkedin.com/in/aarav-mehta', 'https://example.com/resumes/aarav-mehta.pdf',
     'Designs event-driven Java/Spring Boot payment microservices with PostgreSQL, Kafka, and AWS.',
     0, '2026-11-10T09:15:00Z', '2026-12-01T14:20:00Z', NULL, 0),

    ('20000000-0000-0000-0000-000000000002', 'Priya', 'Nair', 'priya.nair@example.com', '+91-9811122233',
     'Full Stack Engineer', 'CloudCraft', 'Pune, India', 4.0, 32000.00, 'USD', 'SCREENING', 'REFERRAL',
     'https://linkedin.com/in/priya-nair', NULL,
     'Builds end-to-end SaaS features using Spring Boot, React, TypeScript, and MySQL.',
     0, '2026-11-14T11:30:00Z', '2026-11-28T10:05:00Z', NULL, 0),

    ('20000000-0000-0000-0000-000000000003', 'Daniel', 'Okafor', 'daniel.okafor@example.com', '+44-7700900123',
     'Staff Software Engineer', 'NorthStar Data', 'London, UK', 9.0, 125000.00, 'USD', 'OFFER', 'LINKEDIN',
     'https://linkedin.com/in/daniel-okafor', 'https://example.com/resumes/daniel-okafor.pdf',
     'Leads platform architecture across Kubernetes, AWS, Kafka, and high-throughput Java services.',
     0, '2026-11-05T08:00:00Z', '2026-12-12T16:45:00Z', NULL, 0),

    ('20000000-0000-0000-0000-000000000004', 'Sofia', 'Martinez', 'sofia.martinez@example.com', '+34-612345678',
     'Frontend Engineer', 'Veloce Apps', 'Madrid, Spain', 3.5, 62000.00, 'USD', 'NEW', 'COMPANY_SITE',
     'https://linkedin.com/in/sofia-martinez', NULL,
     'Specialist in Vue.js, TypeScript, design systems, and accessible B2B dashboards.',
     0, '2026-12-18T13:10:00Z', '2026-12-18T13:10:00Z', NULL, 0),

    ('20000000-0000-0000-0000-000000000005', 'Rohan', 'Kulkarni', 'rohan.kulkarni@example.com', '+91-9765432109',
     'Backend Engineer', 'PayBridge', 'Hyderabad, India', 3.0, 26000.00, 'USD', 'NEW', 'JOB_BOARD',
     NULL, NULL,
     'Hands-on with Java 21, Spring Boot, MySQL query tuning, Redis caching, and Docker.',
     0, '2026-12-19T07:45:00Z', '2026-12-19T07:45:00Z', NULL, 0),

    ('20000000-0000-0000-0000-000000000006', 'Emma', 'Lindqvist', 'emma.lindqvist@example.com', '+46-701234567',
     'Platform DevOps Engineer', 'NordicGrid', 'Remote, Europe', 5.5, 95000.00, 'USD', 'INTERVIEW', 'REFERRAL',
     'https://linkedin.com/in/emma-lindqvist', 'https://example.com/resumes/emma-lindqvist.pdf',
     'Focuses on AWS infrastructure automation, Terraform, Kubernetes, CI/CD, and observability.',
     0, '2026-11-22T15:00:00Z', '2026-12-08T11:20:00Z', NULL, 0),

    ('20000000-0000-0000-0000-000000000007', 'Marcus', 'Chen', 'marcus.chen@example.com', '+1-4155550199',
     'Principal Software Engineer', 'Beacon AI', 'San Francisco, USA', 11.0, 185000.00, 'USD', 'HIRED', 'AGENCY',
     'https://linkedin.com/in/marcus-chen', 'https://example.com/resumes/marcus-chen.pdf',
     'Built multi-tenant recruitment analytics engines on PostgreSQL, Python, Java, and GraphQL.',
     0, '2026-10-20T18:30:00Z', '2026-12-05T17:00:00Z', NULL, 0),

    ('20000000-0000-0000-0000-000000000008', 'Ananya', 'Desai', 'ananya.desai@example.com', '+91-9820011223',
     'Software Engineer', 'ShopPulse', 'Mumbai, India', 2.5, 22000.00, 'USD', 'SCREENING', 'LINKEDIN',
     'https://linkedin.com/in/ananya-desai', NULL,
     'Full-stack developer experienced in Java, Spring Boot, React, and MongoDB.',
     0, '2026-12-02T06:50:00Z', '2026-12-09T09:15:00Z', NULL, 0),

    ('20000000-0000-0000-0000-000000000009', 'Liam', 'Murphy', 'liam.murphy@example.com', '+353-871234567',
     'Senior Full Stack Engineer', 'HarborSaaS', 'Dublin, Ireland', 7.0, 105000.00, 'USD', 'REJECTED', 'JOB_BOARD',
     'https://linkedin.com/in/liam-murphy', NULL,
     'Strong Vue.js and Java microservices background; withdrew from late-stage relocation track earlier.',
     0, '2026-11-01T10:15:00Z', '2026-11-29T12:40:00Z', NULL, 0),

    ('20000000-0000-0000-0000-000000000010', 'Zara', 'Al-Mansoori', 'zara.almansoori@example.com', '+971-501234567',
     'API Architect', 'Emirates Digital', 'Dubai, UAE', 8.0, 118000.00, 'USD', 'INTERVIEW', 'COMPANY_SITE',
     'https://linkedin.com/in/zara-almansoori', 'https://example.com/resumes/zara-almansoori.pdf',
     'Designs secure multi-region APIs using Java, Spring Boot, PostgreSQL, Redis, and AWS.',
     0, '2026-11-25T12:00:00Z', '2026-12-14T15:30:00Z', NULL, 0);

INSERT INTO candidate_skills (candidate_id, skill_id) VALUES
    -- Aarav
    ('20000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001'),
    ('20000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000002'),
    ('20000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000003'),
    ('20000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000004'),
    ('20000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000012'),
    ('20000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000013'),
    -- Priya
    ('20000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000001'),
    ('20000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000002'),
    ('20000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000007'),
    ('20000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000008'),
    ('20000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000010'),
    -- Daniel
    ('20000000-0000-0000-0000-000000000003', '10000000-0000-0000-0000-000000000001'),
    ('20000000-0000-0000-0000-000000000003', '10000000-0000-0000-0000-000000000004'),
    ('20000000-0000-0000-0000-000000000003', '10000000-0000-0000-0000-000000000006'),
    ('20000000-0000-0000-0000-000000000003', '10000000-0000-0000-0000-000000000012'),
    ('20000000-0000-0000-0000-000000000003', '10000000-0000-0000-0000-000000000013'),
    -- Sofia
    ('20000000-0000-0000-0000-000000000004', '10000000-0000-0000-0000-000000000008'),
    ('20000000-0000-0000-0000-000000000004', '10000000-0000-0000-0000-000000000009'),
    ('20000000-0000-0000-0000-000000000004', '10000000-0000-0000-0000-000000000015'),
    -- Rohan
    ('20000000-0000-0000-0000-000000000005', '10000000-0000-0000-0000-000000000001'),
    ('20000000-0000-0000-0000-000000000005', '10000000-0000-0000-0000-000000000002'),
    ('20000000-0000-0000-0000-000000000005', '10000000-0000-0000-0000-000000000005'),
    ('20000000-0000-0000-0000-000000000005', '10000000-0000-0000-0000-000000000010'),
    ('20000000-0000-0000-0000-000000000005', '10000000-0000-0000-0000-000000000011'),
    -- Emma
    ('20000000-0000-0000-0000-000000000006', '10000000-0000-0000-0000-000000000004'),
    ('20000000-0000-0000-0000-000000000006', '10000000-0000-0000-0000-000000000005'),
    ('20000000-0000-0000-0000-000000000006', '10000000-0000-0000-0000-000000000006'),
    ('20000000-0000-0000-0000-000000000006', '10000000-0000-0000-0000-000000000017'),
    ('20000000-0000-0000-0000-000000000006', '10000000-0000-0000-0000-000000000018'),
    -- Marcus
    ('20000000-0000-0000-0000-000000000007', '10000000-0000-0000-0000-000000000001'),
    ('20000000-0000-0000-0000-000000000007', '10000000-0000-0000-0000-000000000003'),
    ('20000000-0000-0000-0000-000000000007', '10000000-0000-0000-0000-000000000014'),
    ('20000000-0000-0000-0000-000000000007', '10000000-0000-0000-0000-000000000015'),
    -- Ananya
    ('20000000-0000-0000-0000-000000000008', '10000000-0000-0000-0000-000000000001'),
    ('20000000-0000-0000-0000-000000000008', '10000000-0000-0000-0000-000000000002'),
    ('20000000-0000-0000-0000-000000000008', '10000000-0000-0000-0000-000000000007'),
    ('20000000-0000-0000-0000-000000000008', '10000000-0000-0000-0000-000000000016'),
    -- Liam
    ('20000000-0000-0000-0000-000000000009', '10000000-0000-0000-0000-000000000001'),
    ('20000000-0000-0000-0000-000000000009', '10000000-0000-0000-0000-000000000002'),
    ('20000000-0000-0000-0000-000000000009', '10000000-0000-0000-0000-000000000009'),
    ('20000000-0000-0000-0000-000000000009', '10000000-0000-0000-0000-000000000013'),
    -- Zara
    ('20000000-0000-0000-0000-000000000010', '10000000-0000-0000-0000-000000000001'),
    ('20000000-0000-0000-0000-000000000010', '10000000-0000-0000-0000-000000000002'),
    ('20000000-0000-0000-0000-000000000010', '10000000-0000-0000-0000-000000000003'),
    ('20000000-0000-0000-0000-000000000010', '10000000-0000-0000-0000-000000000004'),
    ('20000000-0000-0000-0000-000000000010', '10000000-0000-0000-0000-000000000011');

INSERT INTO candidate_notes (id, candidate_id, author, content, created_at) VALUES
    ('30000000-0000-0000-0000-000000000001', '20000000-0000-0000-0000-000000000001', 'Maya Patel',
     'Strong system design round; clearly explained idempotency keys and outbox pattern for payments.', '2026-12-01T14:20:00Z'),
    ('30000000-0000-0000-0000-000000000002', '20000000-0000-0000-0000-000000000002', 'Alex Rivera',
     'Positive initial phone screen. Available for a 30-day notice period.', '2026-11-28T10:05:00Z'),
    ('30000000-0000-0000-0000-000000000003', '20000000-0000-0000-0000-000000000003', 'Maya Patel',
     'Hiring panel approved offer package. Pending final start date confirmation.', '2026-12-12T16:45:00Z'),
    ('30000000-0000-0000-0000-000000000004', '20000000-0000-0000-0000-000000000010', 'Jordan Lee',
     'Deep knowledge of PostgreSQL indexing and multi-region failover. Scheduling manager interview.', '2026-12-14T15:30:00Z');
