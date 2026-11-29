"""Repository settings shared by the native factory commands."""

import json
from pathlib import Path

FACTORY = Path(__file__).resolve().parents[1]
REPO = FACTORY.parent
JOBS = FACTORY / "native-jobs"
CONFIG = json.loads((FACTORY / "config.json").read_text())
CONFIG.update(json.loads((FACTORY / "native-config.json").read_text()))
CONFIG["protected_paths"] += ["factory/bin/*", "factory/native-config.json",
                              ".codex/agents/factory_*.toml", ".agents/skills/factory/*"]
