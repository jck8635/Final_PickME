import { defineConfig, devices } from "@playwright/test";

export default defineConfig({
  testDir: "./e2e",

  globalSetup: "./e2e/global-setup.ts",

  timeout: 360000,

  expect: {
    timeout: 15000,
  },

  workers: 1,
  retries: 0,

  reporter: [["list"], ["html", { open: "never" }]],

  use: {
    ...devices["Desktop Chrome"],
    baseURL: "http://localhost:5173",

    trace: "retain-on-failure",
    screenshot: "only-on-failure",
    video: "retain-on-failure",
  },
});
