from pathlib import Path
from datetime import date

ROOT = Path(__file__).resolve().parent.parent

JOURNAL = ROOT / "docs" / "development-journal.md"
POSTMAN = ROOT / "docs" / "api" / "postman-testing.md"
ERRORS = ROOT / "error.txt"


def append_to_file(path, content):
    path.parent.mkdir(parents=True, exist_ok=True)

    with path.open("a", encoding="utf-8") as file:
        file.write("\n\n")
        file.write(content.strip())
        file.write("\n")

    print(f"Updated: {path.relative_to(ROOT)}")


def main():
    print("\nPaySplit Documentation Generator")
    print("=" * 35)

    feature = input("Feature name: ")
    status = input("Implementation and test status: ")
    overview = input("Feature overview: ")
    classes = input("Classes implemented (comma separated): ")
    endpoints = input("Endpoints (comma separated): ")
    tests = input("Tests completed (comma separated): ")
    limitations = input("Known limitations: ")

    journal_entry = f"""
## {feature}

**Date:** {date.today()}
**Status:** {status}

### Overview
{overview}

### Implemented Components
{classes}

### API Endpoints
{endpoints}

### Testing
{tests}

### Known Limitations
{limitations}
"""

    postman_entry = f"""
## {feature}

**Date:** {date.today()}

### API Endpoints
{endpoints}

### Test Results
{tests}
"""

    append_to_file(JOURNAL, journal_entry)
    append_to_file(POSTMAN, postman_entry)

    add_error = input("Document a resolved error too? (y/n): ").lower()

    if add_error == "y":
        error_id = input("Error ID (example ERR-010): ")
        problem = input("Problem: ")
        cause = input("Cause: ")
        resolution = input("Resolution: ")
        verification = input("Verification: ")

        error_entry = f"""
{error_id}: {feature}

Problem:
{problem}

Cause:
{cause}

Resolution:
{resolution}

Verification:
{verification}
"""

        append_to_file(ERRORS, error_entry)

    print("\nDocumentation generated successfully!")


if __name__ == "__main__":
    main()