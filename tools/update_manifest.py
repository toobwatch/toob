import argparse
import json
import pathlib
import re
import sys

ABIS = ("armeabi-v7a", "arm64-v8a", "x86_64", "x86")


def read_version(gradle_file):
    text = pathlib.Path(gradle_file).read_text(encoding="utf-8")
    code = re.search(r"versionCode\s+(\d+)", text)
    name = re.search(r'versionName\s+"([^"]+)"', text)
    if not code or not name:
        sys.exit("versionCode or versionName not found in " + gradle_file)
    return int(code.group(1)), name.group(1)


def read_changelog(directory):
    entries = {}
    for file in sorted(pathlib.Path(directory).glob("*.txt")):
        lines = []
        for line in file.read_text(encoding="utf-8").splitlines():
            line = line.strip()
            if line.startswith("- "):
                line = line[2:].strip()
            if line:
                lines.append(line)
        key = "changelog" if file.stem == "en" else "changelog_" + file.stem
        entries[key] = lines
    if "changelog" not in entries:
        sys.exit("changelog/en.txt is missing")
    return entries


def download_lists(apk_dir, base_url):
    lists = {}
    for apk in sorted(pathlib.Path(apk_dir).glob("*.apk")):
        url = base_url.rstrip("/") + "/" + apk.name
        abi = next((a for a in ABIS if apk.stem.endswith("_" + a)), None)
        key = "downloadUrlList_" + abi if abi else "downloadUrlList"
        lists.setdefault(key, []).append(url)
    if not lists:
        sys.exit("no APKs found in " + apk_dir)
    if "downloadUrlList" not in lists:
        fallback = lists.get("downloadUrlList_armeabi-v7a") or next(iter(lists.values()))
        lists["downloadUrlList"] = fallback
    return lists


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--gradle", required=True)
    parser.add_argument("--apks", required=True)
    parser.add_argument("--base-url", required=True)
    parser.add_argument("--changelog-dir", required=True)
    parser.add_argument("--out", required=True)
    args = parser.parse_args()

    code, name = read_version(args.gradle)
    release = {"versionCode": code}
    release.update(read_changelog(args.changelog_dir))
    manifest = {"package": download_lists(args.apks, args.base_url), name: release}
    pathlib.Path(args.out).write_text(json.dumps(manifest, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
