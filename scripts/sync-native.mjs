// Copies the native SDKs into this package, so it builds from the same
// code as the Swift package and the Android library (run before publishing).
import { cpSync, existsSync, readFileSync, rmSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const root = join(dirname(fileURLToPath(import.meta.url)), "..");
const sdk = join(root, "..");

const copies = [
  [join(sdk, "ios/Sources/Letterbox"), join(root, "ios/Letterbox")],
  [join(sdk, "android/letterbox/src/main"), join(root, "android/vendor")],
];
let copied = 0;
for (const [from, to] of copies) {
  if (!existsSync(from)) {
    // In the published repo (useLetterbox/letterbox-react-native) the native
    // code comes already copied: keep it.
    if (existsSync(to)) continue;
    throw new Error(`Missing ${from}`);
  }
  rmSync(to, { recursive: true, force: true });
  cpSync(from, to, { recursive: true });
  copied++;
}

// The module says which SDK sessions come from ("expo/1.0.0"): keep it in step.
const version = JSON.parse(readFileSync(join(root, "package.json"), "utf8")).version;
for (const file of ["ios/LetterboxModule.swift", "android/src/main/java/com/useletterbox/reactnative/LetterboxModule.kt"]) {
  if (!readFileSync(join(root, file), "utf8").includes(`"${version}"`)) {
    throw new Error(`${file} doesn't say version ${version}`);
  }
}
console.log(copied ? "Copied the iOS and Android SDKs." : "Using the iOS and Android SDKs already here.");
