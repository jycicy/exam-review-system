import fs from "node:fs";
import puppeteer from "puppeteer-core";

const info = JSON.parse(fs.readFileSync("/tmp/demo-flow-result.json", "utf8"));
const outDir = "/opt/cursor/artifacts/screenshots";
fs.mkdirSync(outDir, { recursive: true });
const browser = await puppeteer.launch({
  executablePath: "/opt/google/chrome/chrome",
  headless: true,
  args: ["--no-sandbox", "--disable-dev-shm-usage"]
});

async function login(page, user, password) {
  await page.goto("http://127.0.0.1:43123/login", { waitUntil: "networkidle0" });
  await page.evaluate(() => { sessionStorage.clear(); localStorage.clear(); });
  await page.goto("http://127.0.0.1:43123/login", { waitUntil: "networkidle0" });
  const inputs = await page.$$("input");
  await inputs[0].type(user);
  await inputs[1].type(password);
  await Promise.all([
    page.waitForNavigation({ waitUntil: "networkidle0" }),
    page.click("button.el-button--primary")
  ]);
}

const shots = [
  ["login", null],
  ["today", "student"],
  ["questions", "student"],
  ["entry", "student"],
  ["review", "student"],
  ["stats", "student"],
  ["admin", "admin"]
];
const sizes = [
  ["1440", 1440, 900],
  ["390", 390, 844]
];

for (const [sizeName, width, height] of sizes) {
  const page = await browser.newPage();
  await page.setViewport({ width, height, deviceScaleFactor: 1 });
  page.setDefaultTimeout(20000);
  let role = null;
  for (const [name, who] of shots) {
    if (who !== role) {
      if (who === "student") await login(page, info.user, "pass1234");
      if (who === "admin") await login(page, "admin", "AdminPass456");
      role = who;
    }
    const path = name === "login" ? "/login" : name === "today" ? "/" : name === "questions" ? "/questions" : name === "entry" ? "/questions/new" : name === "review" ? "/review" : name === "stats" ? "/stats" : "/admin";
    await page.goto("http://127.0.0.1:43123" + path, { waitUntil: "networkidle0" });
    if (name === "login") {
      await page.evaluate(() => { sessionStorage.clear(); localStorage.clear(); });
      await page.goto("http://127.0.0.1:43123/login", { waitUntil: "networkidle0" });
      role = null;
    }
    await new Promise((r) => setTimeout(r, 400));
    await page.screenshot({ path: `${outDir}/${sizeName}-${name}.png`, fullPage: false });
    console.log("saved", sizeName, name);
  }
  await page.close();
}
await browser.close();
