module.exports = {
  preset: 'ts-jest',
  setupFiles: ['<rootDir>/tests/setup.cjs'],
  setupFilesAfterEnv: ['<rootDir>/tests/cleanup.ts'],
  testEnvironment: 'node',
  testMatch: ['**/tests/**/*.test.ts'],
  verbose: true,

  clearMocks: true
};
