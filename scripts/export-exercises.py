#!/usr/bin/env python3
"""Export the app's built-in exercises for DotSuite's review page, and check them on the way.

Stops when an exercise lacks a name in one of the five languages, or when two exercises answer to
the same name in any of them: the app would then send people to the wrong one.
"""
import argparse
import json
import re
import unicodedata
from pathlib import Path

LANGUAGES = {"en": "values", "ar": "values-ar", "de": "values-de", "fr": "values-fr", "ru": "values-ru"}

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--output", required=True, type=Path)
args = parser.parse_args()
main = Path(__file__).resolve().parents[1] / "app" / "src" / "main"
source = main / "java" / "com" / "FreeRave" / "shredzilla"


def lookup_key(name):
    """The same rule as normalizeExerciseLookupKey in CommunityCatalog.kt."""
    plain = "".join(c for c in unicodedata.normalize("NFD", name.strip().lower()) if unicodedata.category(c) != "Mn")
    plain = plain.replace("\u0640", "").replace("ة", "ه").replace("ى", "ي")
    words = [w for w in re.split(r"[\W_]+", plain) if w]
    return " ".join(w[2:] if w.startswith("ال") and len(w) > 4 else w for w in words)


def exercise_id(name):
    """The same rule as exerciseIdOf in ExerciseModels.kt, for the names used here."""
    return re.sub(r"[ /]", "_", name.strip().lower())


catalog = (source / "models" / "ExerciseCatalog.kt").read_text()
groups = [
    (muscle, re.findall(r'"([^"]+)"', names))
    for muscle, names in re.findall(r'CatalogGroup\(\s*"(\w+)",\s*listOf\((.*?)\)\s*\)', catalog, re.S)
]
resources = {}
for file in ("CatalogText.kt", "ExerciseNameText.kt"):
    text = (source / "localization" / file).read_text()
    resources.update(re.findall(r'^\s+"([^"]+)" -> R\.string\.(\w+)$', text, re.M))
strings = {}
for language, folder in LANGUAGES.items():
    strings[language] = {}
    for file in ("localized_strings.xml", "exercise_names.xml"):
        text = (main / "res" / folder / file).read_text()
        for key, value in re.findall(r'<string name="(\w+)"[^>]*>"(.*?)"</string>', text, re.S):
            strings[language][key] = value.replace("\\'", "'").replace("&amp;", "&")
spoken = {
    name: re.findall(r'"([^"]+)"', others)
    for name, others in re.findall(r'"([^"]+)" to listOf\(([^)]*)\)', (source / "community" / "ExerciseNames.kt").read_text())
}

exercises, problems, owners = [], [], {}
for muscle, names in groups:
    for name in names:
        translations = {}
        for language in LANGUAGES:
            value = strings[language].get(resources.get(name, ""))
            if not value:
                problems.append(f"{name}: no name in {language}")
            else:
                translations[language] = value
        if translations.get("en") != name:
            problems.append(f"{name}: English text is {translations.get('en')!r}")
        also = spoken.pop(name, [])
        for value in {name, *translations.values(), *also}:
            owners.setdefault(re.sub(r"s$", "", lookup_key(value)), set()).add(name)
        exercises.append({"id": exercise_id(name), "name": name, "muscle": muscle, "names": translations, "also": also})
problems += [f"{sorted(names)} share the name {key!r}" for key, names in owners.items() if len(names) > 1]
problems += [f"{name}: gym names for an exercise that isn't in the list" for name in spoken]
if len({e["id"] for e in exercises}) != len(exercises):
    problems.append("Two exercises have the same id")
if problems:
    raise SystemExit("Not exported:\n" + "\n".join(problems))
args.output.parent.mkdir(parents=True, exist_ok=True)
args.output.write_text("[\n" + ",\n".join("  " + json.dumps(e, ensure_ascii=False) for e in exercises) + "\n]\n")
print(f"Exported {len(exercises)} exercises to {args.output}")
