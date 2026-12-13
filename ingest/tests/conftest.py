import sys
from pathlib import Path

# Makes the `ingest` package importable when pytest runs from the repository root or from ingest/.
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
