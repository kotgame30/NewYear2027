"""Publish finished models and textures while a test client is reading them."""
from pathlib import Path
from tempfile import NamedTemporaryFile
from time import sleep


def put(path, data):
    """Keep resource names valid for the entire write and skip byte-identical bakes."""
    try:
        if path.read_bytes()==data:
            return
    except (FileNotFoundError,PermissionError):
        pass
    # In this source tree the tools and resources directories share a volume.
    # Staging outside resources keeps transient files out of a concurrent jar.
    here=Path(__file__).resolve().parent
    staging=here if here.parent in path.parents else path.parent
    tmp=None
    try:
        with NamedTemporaryFile(dir=staging,prefix=".frost-art-",suffix=".tmp",delete=False) as out:
            tmp=Path(out.name)
            out.write(data)
        for attempt in range(10):
            try:
                tmp.replace(path)
                tmp=None
                return
            except PermissionError:
                # A reader on Windows can temporarily hold a non-shareable handle.
                if attempt==9:
                    raise
                sleep(min(.25,.014*2**attempt))
    finally:
        if tmp is not None:
            tmp.unlink(missing_ok=True)
