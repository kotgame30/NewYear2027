"""Static Snowroot meshes from the installed R13.2 archive, in block units."""
from io import BytesIO
from zipfile import ZipFile

import numpy as np


def read(jar_path):
    """Return {name: (texture resource, float32 quads)} for the bind poses."""
    with ZipFile(jar_path) as jar:
        jar.getinfo("assets/snowroot/textures/fir.png")
        stream = BytesIO(jar.read("data/snowroot/models.bin"))

    def take(size):
        data = stream.read(size)
        if len(data) != size:
            raise ValueError("Truncated Snowroot model")
        return data

    def count():
        return int.from_bytes(take(4), "big")

    def string():
        return take(int.from_bytes(take(2), "big")).decode("utf-8")

    bank = {}
    for _ in range(count()):
        model = string()
        groups = []
        for _ in range(count()):
            string()  # Part name
            take(12)  # Pivot used only by the dungeon animation
            for _ in range(count()):
                material, size = count(), count()
                # Timber.write uses model-space positions and normalized UVs.
                src = np.frombuffer(take(size * 92), dtype=">f4").reshape(size, 23)
                quads = np.empty((size, 24), dtype=np.float32)
                quads[:, :3] = src[:, :3]
                quads[:, 3] = 1 <= material <= 3
                quads[:, 4:] = src[:, 3:]
                groups.append(quads)
        if groups:
            bank[model] = ("snowroot:textures/fir.png", np.concatenate(groups))
    if stream.read(1):
        raise ValueError("Unexpected trailing data in Snowroot model bank")
    return bank
