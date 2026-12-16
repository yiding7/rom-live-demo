"""Build only the local LIVE edition from the exact private Actions revision."""
from pathlib import Path
import hashlib
import subprocess
import sys

revision="9e4b87d90741b65eb2683725f216ae5a935ddaee"
here=Path(__file__).resolve().parent
cache=Path(".local/xeo")/("juggle-"+revision[:7])
cache.mkdir(parents=True,exist_ok=True)
dest=Path(sys.argv[1])
dest.mkdir(parents=True,exist_ok=True)
for line in (here/"juggle-sources.tsv").read_text().splitlines():
    name,blob=line.split()
    path=cache/name
    data=path.read_bytes() if path.exists() else subprocess.check_output([
        "gh","api","-H","Accept: application/vnd.github.raw+json",
        f"repos/xeolab/juggle-pop/contents/games/juggle-pop/java/{name}?ref={revision}"])
    if hashlib.sha1(f"blob {len(data)}\0".encode()+data).hexdigest()!=blob:
        raise ValueError(f"Unexpected source {name} at {revision}")
    if not path.exists():path.write_bytes(data)
    (dest/name).write_bytes(data)
subprocess.run(["patch","-s","-p1","-i",here/"juggle.patch"],cwd=dest,check=True)
