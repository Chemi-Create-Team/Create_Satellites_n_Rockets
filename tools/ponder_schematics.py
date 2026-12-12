"""Writes the Ponder schematics in assets/create_aerospace_engineering/ponder. Run: python3 tools/ponder_schematics.py"""
import gzip
import struct
from pathlib import Path

OUT = Path(__file__).resolve().parent.parent / 'src/main/resources/assets/create_aerospace_engineering/ponder'
MOD = 'create_aerospace_engineering'


def text(value):
    encoded = value.encode('utf8')
    return struct.pack('>H', len(encoded)) + encoded


def named(kind, name, payload):
    return bytes([kind]) + text(name) + payload


def integer(value):
    return struct.pack('>i', value)


def ints(name, values):
    return named(9, name, b'\x03' + integer(len(values)) + b''.join(integer(v) for v in values))


def compound(fields):
    return b''.join(fields) + b'\x00'


def compounds(name, values):
    return named(9, name, b'\x0a' + integer(len(values)) + b''.join(values))


class Structure:
    def __init__(self, width, height, floor):
        self.size = width, height, width
        self.states, self.blocks = [], {}
        for x in range(width):
            for z in range(width):
                self.block(x, 0, z, floor)

    def block(self, x, y, z, name, **properties):
        assert all(0 <= c < limit for c, limit in zip((x, y, z), self.size)) and (x, y, z) not in self.blocks
        key = name, tuple(sorted(properties.items()))
        if key not in self.states:
            self.states.append(key)
        self.blocks[x, y, z] = compound([ints('pos', (x, y, z)), named(3, 'state', integer(self.states.index(key)))])

    def save(self, name):
        palette = []
        for block, properties in self.states:
            fields = [named(8, 'Name', text(block))]
            if properties:
                fields.append(named(10, 'Properties', compound([named(8, k, text(v)) for k, v in properties])))
            palette.append(compound(fields))
        root = compound([named(3, 'DataVersion', integer(3955)), ints('size', self.size), compounds('palette', palette),
            compounds('blocks', list(self.blocks.values())), compounds('entities', [])])
        payload = bytearray(gzip.compress(named(10, '', root), mtime=0))
        payload[9] = 255
        OUT.mkdir(parents=True, exist_ok=True)
        (OUT / f'{name}.nbt').write_bytes(payload)


def main():
    launch = Structure(5, 5, 'minecraft:smooth_stone')
    launch.block(2, 1, 2, f'{MOD}:launch_pad', powered='false')
    launch.block(3, 1, 2, 'minecraft:redstone_block')
    launch.save('satellite_payloads')
    gps = Structure(9, 5, 'minecraft:smooth_stone')
    # The large dish keeps its original Create: Frontier Science id.
    gps.block(4, 1, 4, 'create_frontier_science:me_parabolic_antenna', facing='west', lit='true')
    gps.save('satellite_gps')
    assembly = Structure(7, 6, 'minecraft:smooth_stone')
    assembly.block(3, 1, 3, 'create:creative_motor', facing='up')
    assembly.block(3, 2, 3, f'{MOD}:satellite_assembly_table', facing='west', assembled='true')
    assembly.block(5, 2, 3, 'create:brass_funnel', facing='east', extracting='false', powered='false', waterlogged='false')
    for x in range(1, 6):
        assembly.block(x, 1, 5, 'minecraft:glass')
        assembly.block(x, 2, 5, 'minecraft:glass')
    assembly.save('satellite_assembly')
    panels = Structure(7, 5, 'minecraft:smooth_stone')
    panels.block(3, 1, 3, f'{MOD}:gps_satellite', facing='north', open='false', full_size='true')
    panels.save('satellite_panels')


if __name__ == '__main__':
    main()
