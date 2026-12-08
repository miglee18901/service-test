"""Repack the styles entry of a trusted offer-versions workbook."""

import argparse
from pathlib import Path
from zipfile import ZIP_STORED, BadZipFile, ZipFile


STYLES_ENTRY = "xl/styles.xml"
MAX_ARCHIVE_BYTES = 32 * 1024 * 1024
MAX_EXPANDED_BYTES = 64 * 1024 * 1024
MAX_STYLES_BYTES = 2 * 1024 * 1024


def repair(source_path, output_path):
    if source_path.stat().st_size > MAX_ARCHIVE_BYTES:
        raise ValueError("Workbook exceeds the 32 MiB input limit")

    with ZipFile(source_path) as source:
        entries = source.infolist()
        names = {entry.filename for entry in entries}
        if len(names) != len(entries) or STYLES_ENTRY not in names:
            raise ValueError("Expected one xl/styles.xml entry and no duplicate ZIP entries")
        if source.getinfo(STYLES_ENTRY).file_size > MAX_STYLES_BYTES:
            raise ValueError("xl/styles.xml exceeds the 2 MiB limit")
        if sum(entry.file_size for entry in entries) > MAX_EXPANDED_BYTES:
            raise ValueError("Workbook exceeds the 64 MiB expanded size limit")

        # Exclusive creation keeps the original workbook and existing output intact.
        with output_path.open("xb") as output:
            try:
                with ZipFile(output, "w") as repaired:
                    repaired.comment = source.comment
                    for entry in entries:
                        data = source.read(entry)
                        if entry.filename == STYLES_ENTRY:
                            # Store the same XML bytes without compression so POI can read it.
                            entry.compress_type = ZIP_STORED
                        repaired.writestr(entry, data)
            except Exception:
                output.close()
                output_path.unlink()
                raise


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path, help="Original workbook")
    parser.add_argument("output", type=Path, help="Path for the repaired workbook")
    options = parser.parse_args()
    try:
        repair(options.source, options.output)
    except (OSError, ValueError, BadZipFile, RuntimeError, NotImplementedError) as error:
        parser.exit(1, f"Unable to repair workbook: {error}\n")
    print(f"Repaired workbook: {options.output}")


if __name__ == "__main__":
    main()
