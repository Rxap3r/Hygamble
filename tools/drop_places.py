"""Builds the list of where items drop from checkouts of two public repositories (both MIT).

python3 tools/drop_places.py <NotEnoughUpdates-REPO> <SkyHanni-REPO> src/main/resources/assets/hygamble/drop_places.tsv

One line per place and item. An item that drops in several places has several lines. Dyes are left out: they have a
setting of their own.
"""
import glob
import json
import re
import sys

neu, hanni, target = sys.argv[1:4]
SLAYERS = {'Revenant Horror': 'ZOMBIE', 'Tarantula Broodfather': 'SPIDER', 'Sven Packmaster': 'WOLF',
           'Voidgloom Seraph': 'ENDERMAN', 'Inferno Demonlord': 'BLAZE', 'Riftstalker Bloodfiend': 'VAMPIRE'}
# Mobs of the other places, as named in the item repository.
# Voidlings are left out of the End, as they belong to the Enderman slayer.
MOBS = {
    'FARMING': r'Beetle|Cricket|Dragonfly|Earthworm|Field Mouse|Firefly|Fly|Locust|Mite|Mosquito|Moth|Praying Mantis|Rat|Slug',
    'MINING': r'Ghost|Scatha|Worm|Automaton|Bal|Boss Corleone|Key Guardian|Butterfly|Sludge|Yog|Grunt|Littlefoot'
              r'|Abyssal Miner|Creeperlobber|Fireslinger|Knifethrower|Murderlover|Angry Archeologist'
              r'|Goblin.*|(Diamond|Golden) Goblin|Glacite .*|.* Corpse',
    'FORAGING': r'.* Tree Gift',
    'END': r'Enderman|Endermite|End Stone Protector|Obsidian Defender|Seer|Watcher|Zealot.*|.* Ender Dragon',
    'CRIMSON': r'Ashfang|Barbarian Duke X|Bladesoul|Mage Outlaw|Magma Boss|Vanquisher',
}
ROMAN = ['', 'I', 'II', 'III', 'IV', 'V', 'VI', 'VII', 'VIII', 'IX', 'X']


def read(path):
    with open(path, encoding='utf-8') as file:
        return json.load(file)


names = {}
found = set()


def add(place, item_id):
    item_id = item_id.replace(':', ';') if re.search(r':\d+$', item_id) else item_id
    name = names.get(item_id)
    if name:
        found.add((place, name))


drops = []
for path in glob.glob(neu + '/items/*.json'):
    data = read(path)
    item_id, name = data['internalname'], re.sub('§.', '', data['displayname']).strip()
    for recipe in data.get('recipes', []):
        if recipe.get('type') == 'drops':
            mob = re.sub('§.', '', recipe.get('name', '')).strip()
            drops += [(mob, d['id']) for d in recipe['drops']]
    if item_id.startswith('DYE_'):
        continue
    if name == 'Enchanted Book':
        if ';' not in item_id:
            continue
        # The name of a book is only in its id: ULTIMATE_ONE_FOR_ALL;1 is One For All I.
        key, level = item_id.split(';')
        key = re.sub('_NEW$', '', key)
        if key not in ('ULTIMATE_JERRY', 'ULTIMATE_WISE'):
            key = key.removeprefix('ULTIMATE_')
        name = ' '.join(w.capitalize() for w in key.split('_')) + ' ' + ROMAN[int(level)]
        name = re.sub(' (Of|The) ', lambda m: m.group().lower(), name)
    name = re.sub(r'^\[Lvl[^\]]*\] ', '', name)
    name = re.sub(r'^[^\w"\']+', '', name)
    name = re.sub(r'( Rune) [IVX]+$', r'\1', name)
    names[item_id] = name
names['WISP_POTION'] = "Wisp's Ice-Flavored Water"

# The list of slayer drops is also in the item repository, for the RNG meter; each has a few the other lacks.
meter = read(neu + '/constants/rngscore.json')
for listed in (read(hanni + '/constants/SlayerProfitTrackerItems.json')['slayers'], meter['slayer']):
    for boss, item_ids in listed.items():
        for item_id in item_ids:
            add(SLAYERS[boss], item_id)
for floor in meter['catacombs'].values():
    for item_id in floor:
        add('DUNGEONS', item_id)
for item_id in read(hanni + '/constants/DianaDrops.json')['diana_drops']:
    add('DIANA', item_id)
for item_id in read(hanni + '/constants/DragonProfitTrackerItems.json')['items']:
    add('END', item_id)
for item_id in read(hanni + '/constants/GhostDrops.json')['ghost_drops']:
    add('MINING', item_id)
for item_ids in read(hanni + '/constants/FishingProfitItems.json')['categories'].values():
    for item_id in item_ids:
        add('FISHING', item_id)
for item_id in read(hanni + '/constants/ArmorDrops.json')['special_crops']:
    add('FARMING', item_id)
for mob, item_id in drops:
    for place, pattern in MOBS.items():
        if re.fullmatch(pattern, mob):
            add(place, item_id)

with open(target, 'w', encoding='utf-8') as out:
    out.writelines(sorted(f'{place}\t{name}\n' for place, name in found))
