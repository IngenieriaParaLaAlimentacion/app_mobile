#!/usr/bin/env python3
"""Generate the bundled WHO growth reference and its parity cases from the backend export.

From the backend, run
poetry run python scripts/export_anthropometry_reference.py --output /path/to/mobile/scripts/anthropometry/reference.json
Then run this script from Mobile. CI runs it with --check to keep the generated Kotlin in sync.
"""
import argparse
import hashlib
import json
import math
from pathlib import Path

PACKAGE = "ar.com.ingenieriaalimentacion.domain.usecase.measurement"
ROOT = Path(__file__).resolve().parents[1]
SOURCE_DIR = Path("kotlin/ar/com/ingenieriaalimentacion/domain/usecase/measurement")
DEFAULT_INPUT = ROOT / "scripts/anthropometry/reference.json"
INDICATORS = {"length_for_age", "weight_for_age", "bmi_for_age", "height_for_age"}
SEVERITIES = {"medium", "high", "critical", None}


def canonical_json(value):
    return json.dumps(value, ensure_ascii=False, allow_nan=False, separators=(",", ":"), sort_keys=True)


def require(condition, message):
    if not condition:
        raise ValueError(message)


def text(value):
    return isinstance(value, str) and bool(value.strip())


def finite(value):
    return type(value) in {float, int} and math.isfinite(value)


def validate_reference(reference):
    """Mirror the backend's GrowthReference validation so a bad export fails here, not on devices."""
    require(reference["schema_version"] == 1, "Unsupported reference schema")
    require(text(reference["version"]), "Missing reference version")
    cap = reference["pediatric_max_month"]
    require(type(cap) is int and cap >= 24, "Invalid pediatric age limit")
    occupied = set()
    indicators = set()
    for ref in reference["references"]:
        indicator = ref["indicator"]
        indicators.add(indicator)
        require(indicator in INDICATORS, f"Unknown indicator {indicator}")
        require(text(ref["source"]), f"Missing provenance for {indicator}")
        first, last = ref["first_month"], ref["last_month"]
        lower, upper = (0, 23) if indicator in {"length_for_age", "weight_for_age"} else (24, cap)
        require(type(first) is int and type(last) is int and lower <= first <= last <= upper, "Invalid reference range")
        months = {(indicator, month) for month in range(first, last + 1)}
        require(not (months & occupied), f"Overlapping reference range for {indicator}")
        occupied.update(months)
        require(ref["formula"] in {"lms", "lms_extended"}, "Unsupported standardization formula")
        method = {"length_for_age": "recumbent", "height_for_age": "standing"}.get(indicator)
        require(ref.get("stature_method") == method, "Invalid stature method")
        offset = ref.get("alternate_method_offset_cm")
        require(offset is None or method is not None and finite(offset), "Invalid alternate stature offset")
        rows = set()
        for row in ref["rows"]:
            key = row["sex"], row["age"]
            require(key[0] in {"female", "male"} and type(key[1]) is int and key not in rows,
                    f"Invalid or duplicate reference row {key}")
            require(all(finite(row[field]) for field in ("lambda", "median", "sigma")) and
                    row["median"] > 0 and row["sigma"] > 0, f"Invalid reference parameters {key}")
            rows.add(key)
        expected = {(sex, month) for sex in ("female", "male") for month in range(first, last + 1)}
        require(rows == expected, f"Reference rows must cover each sex and month once for {indicator}")
        bands = ref["bands"]
        require(bands and bands[0]["lower"] is None and bands[-1]["upper"] is None, "Incomplete score intervals")
        for i, band in enumerate(bands):
            require(text(band["classification"]) and text(band["label"]) and band["severity"] in SEVERITIES,
                    "Invalid classification")
            require(type(band["include_lower"]) is bool and type(band["include_upper"]) is bool,
                    "Invalid score boundary flags")
            lo, hi = band["lower"], band["upper"]
            require((lo is None or finite(lo)) and (hi is None or finite(hi)), "Invalid score boundary")
            require(lo is None or hi is None or lo < hi, "Empty score interval")
            if i:
                previous = bands[i - 1]
                require(lo is not None and previous["upper"] == lo and
                        previous["include_upper"] != band["include_lower"], "Missing or overlapping score boundary")
    require(indicators == INDICATORS, "Incomplete indicator set")
    for indicator in INDICATORS:
        lower, upper = (0, 23) if indicator in {"length_for_age", "weight_for_age"} else (24, cap)
        require(all((indicator, age) in occupied for age in range(lower, upper + 1)),
                f"Incomplete product age range for {indicator}")


def kotlin_string(value):
    return json.dumps(value, ensure_ascii=False).replace("$", r"\$")


def kotlin_json(value):
    raw = canonical_json(value)
    parts = [kotlin_string(raw[start:start + 8000]) for start in range(0, len(raw), 8000)]
    if len(parts) == 1:
        return parts[0]
    return "listOf(\n" + "".join(f"        {part},\n" for part in parts) + '    ).joinToString("")'


def generate(artifact):
    reference, commit, digest, cases = (artifact[key] for key in ("reference", "backend_commit", "sha256", "cases"))
    validate_reference(reference)
    require(isinstance(cases, list) and cases, "Missing backend parity cases")
    require(text(commit) and text(digest), "Missing backend artifact provenance")
    payload = {key: artifact[key] for key in ("reference", "cases", "backend_commit")}
    require(hashlib.sha256(canonical_json(payload).encode()).hexdigest() == digest, "Backend artifact digest differs")
    header = f"package {PACKAGE}\n\n// Generated by scripts/generate_anthropometry_reference.py. Do not edit.\n"
    main = header + (
        f"// WHO growth reference {reference['version']} exported from backend commit {commit}.\n"
        "internal object BundledGrowthReference {\n"
        f"    val referenceJson: String = {kotlin_json(reference)}\n"
        f"    const val BACKEND_COMMIT: String = {kotlin_string(commit)}\n"
        f"    const val SHA256: String = {kotlin_string(digest)}\n"
        "}\n"
    )
    tests = header + f"internal val bundledGrowthParityCasesJson: String = {kotlin_json(cases)}\n"
    return {
        ROOT / "composeApp/src/commonMain" / SOURCE_DIR / "BundledGrowthReference.kt": main,
        ROOT / "composeApp/src/commonTest" / SOURCE_DIR / "BundledGrowthParityCases.kt": tests,
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--input", type=Path, default=DEFAULT_INPUT)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    try:
        if not args.input.exists():
            raise ValueError(f"Reference artifact missing: {args.input}")
        artifact = json.loads(args.input.read_text())
        for path, expected in generate(artifact).items():
            if args.check:
                require(path.exists() and path.read_text() == expected, f"Generated reference differs: {path}")
            else:
                path.write_text(expected)
    except (KeyError, TypeError, ValueError) as error:
        parser.exit(1, f"{error}\n")


if __name__ == "__main__":
    main()
