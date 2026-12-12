import sys
from pathlib import Path

# Makes `app` importable when pytest runs from the repository root or from scan-processor/.
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
