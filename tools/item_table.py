"""Builds the list of item looks from a checkout of the NotEnoughUpdates item repository (MIT).

python3 tools/item_table.py <folder of NotEnoughUpdates-REPO> src/main/resources/assets/hygamble/skyblock_items.tsv
"""
import base64
import glob
import json
import re
import sys

SKIP_ID = re.compile(r'_(MONSTER|NPC|BOSS|ANIMAL|MINIBOSS|SC|MAYOR)$')
SKIP_NAME = re.compile(r' Minion |Abiphone| Skin$|^Enchanted Book$|Potion|\bMap\b|Travel Scroll|Personality|Furniture')
SKIP_MODEL = ('minecraft:enchanted_book', 'minecraft:potion', 'minecraft:filled_map')
# Named differently in chat, or left out above.
EXTRA = {'Enchanted Book': ('ENCHANTED_BOOK', 'enchanted_book', ''),
         "Wisp's Ice-Flavored Water": ('WISP_POTION', 'splash_potion', '')}

items, pets = {}, {}
for path in sorted(glob.glob(sys.argv[1] + '/items/*.json')):
    data = json.load(open(path, encoding='utf-8'))
    item_id, nbt = data['internalname'], data.get('nbttag', '')
    name = re.sub('§.', '', data['displayname']).strip()
    model = re.search(r'ItemModel:"([^"]+)"', nbt)
    model = model.group(1) if model else ''
    skin = re.search(r'Value:"([^"]+)"', nbt)
    if skin:
        skin = re.search(r'texture/([0-9a-f]+)', base64.b64decode(skin.group(1) + '===').decode('utf-8', 'replace'))
    skin = skin.group(1) if skin else ''
    if SKIP_ID.search(item_id):
        continue
    if name.startswith('[Lvl'):
        pets[re.sub(r'^\[Lvl[^\]]*\] ', '', name)] = (item_id, model, skin)
    else:
        items.setdefault(name, (item_id, model, skin))

table = {}
for name, look in items.items():
    if SKIP_NAME.search(name) or look[1] in SKIP_MODEL:
        continue
    name = re.sub(r'^[◆✦⚚\s]+', '', name)
    name = re.sub(r'( Rune) [IVX]+$', r'\1', name)
    name = re.sub(r'\s*[✪➊➋➌➍➎]+$', '', name)
    if name and (look[1] or look[2]):
        table.setdefault(name, look)
for name, look in pets.items():
    table.setdefault(name, look)
table.update(EXTRA)

lines = []
for name, (item_id, model, skin) in table.items():
    model = (model or 'player_head').removeprefix('minecraft:')
    lines.append('\t'.join([name, item_id.split(';')[0], model, skin]).rstrip('\t') + '\n')
with open(sys.argv[2], 'w', encoding='utf-8') as out:
    out.writelines(sorted(lines))
