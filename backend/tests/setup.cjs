// Only use a dedicated disposable PostgreSQL test database when explicitly supplied.
process.env.DATABASE_URL=process.env.INSTABOT_TEST_DATABASE_URL || 'sqlite::memory:';
