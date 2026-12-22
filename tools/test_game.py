"""Play the mod's rules in a running game and compare what happens with what should.

Start the game first, with a control socket and cheats, then:
    py -3 tools/test_game.py <horizon-ctl> <socket> [part ...]

`table` checks every food's values, `eat` meals and variety, `effects` what each level does, `burn` how
hunger empties the nutrients, `death` dying, `screens` the bars, the finder and the browser, `hud` the
strip's pixels (needs Pillow and a 1280x720 window). All when none is named. Parts can run at the same
time in clients of their own. `derived` only runs when named: it needs a data pack that empties
both files under data/dynamicnutrition/nutrition/, and compares with the Java edition's export given in
the environment variable JAVA_EXPORT.
"""
import csv
import json
import os
import re
import subprocess
import sys
import tempfile
import time

CTL, SOCKET = sys.argv[1:3]
PARTS = sys.argv[3:] or ['table', 'eat', 'effects', 'burn', 'death', 'screens', 'hud']
MOD = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
NAMES = ['carbohydrates', 'protein', 'fat', 'vitamins', 'minerals']
failed = []


def ctl(*words):
    done = subprocess.run([CTL, '--socket', SOCKET, *map(str, words)], capture_output=True, timeout=60)
    reply = json.loads(done.stdout or done.stderr)
    if 'error' in reply:
        raise SystemExit('%s: %s' % (' '.join(map(str, words)), reply['error']))
    return reply


def run(*lines):
    for line in lines:
        ctl('command', line)


def check(name, got, want):
    if got != want:
        failed.append(name)
    print('%s %s%s' % ('ok  ' if got == want else 'FAIL', name, '' if got == want else ': %r, not %r' % (got, want)), flush=True)


def near(name, got, want, by=0.001):
    check(name, got if abs(got - want) > by else want, want)


def said(command, lines=1):
    """What a command answers in the chat, the first line first."""
    run(command)
    ctl('wait', 3)
    return ctl('messages', lines)['chat'][::-1]


def levels():
    """The five levels, as the player sees them."""
    return [int(re.search(r': (\d+) / 100', line).group(1)) for line in said('dynamicnutrition get', 5)]


def number(command):
    return float(re.findall(r'-?\d+(?:\.\d+)?(?:E-?\d+)?', said(command)[-1])[-1])


def attribute(name):
    return number('attribute @s minecraft:%s get' % name)


def hunger():
    return [number('data get entity @s ' + tag) for tag in ('foodLevel', 'foodSaturationLevel')]


def put(**values):
    for name, value in values.items():
        run('dynamicnutrition set %s %d' % (name, value))


def effects():
    return {e['id'].split(':')[-1] for e in ctl('effects')['effects']['active']}


def second(count=1):
    ctl('wait', 20 * count + 5)


def fresh():
    """Survival on a stone floor, fed, unhurt, at forty of everything, with nothing remembered."""
    run('gamerule send_command_feedback true', 'gamemode creative', 'time set noon', 'clear @s', 'effect clear @s',
        'fill -4 200 -4 4 200 4 stone', 'fill -4 201 -4 4 205 4 air', 'tp @s 0.5 201 0.5')
    second()
    run('gamemode survival', 'effect give @s instant_health 1 10', 'effect give @s saturation 1 20',
        'dynamicnutrition set all 40', 'dynamicnutrition forget')
    second(2)


def starve():
    """Down to a few points of food and no saturation."""
    run('effect give @s hunger 5 255')
    second(5)
    run('effect clear @s')
    ctl('wait', 5)
    print('     hungry:', hunger())


def explicit():
    values = {}
    for name in ('base_ingredients', 'vanilla'):
        with open(os.path.join(MOD, 'data', 'dynamicnutrition', 'nutrition', name + '.json'), encoding='utf-8') as f:
            values.update(json.load(f))
    return {item: [min(32, food.get(n, 0)) for n in NAMES] for item, food in values.items()}


def exported():
    """The table the game worked out, by item."""
    line = said('dynamicnutrition export')[-1]
    print('     ' + line)
    game = os.environ.get('GAME_DIR') or os.path.dirname(os.path.abspath(SOCKET))
    with open(os.path.join(game, 'horizon-mod-data', 'dynamicnutrition', 'foods.csv'), encoding='utf-8') as f:
        return {row['item']: row for row in csv.DictReader(f)}


def of(row):
    return [int(row[n]) for n in NAMES]


def eat(item, count=1):
    run('item replace entity @s weapon.mainhand with %s %d' % (item, count))
    ctl('wait', 5)
    ctl('use-item', '--hold', 1.9)
    ctl('wait', 5)


run('tick rate 20', 'difficulty peaceful', 'difficulty easy', 'gamerule spawn_mobs false', 'gamerule advance_time false',
    'forceload add 0 0', 'tp @s 0.5 201 0.5')
second()

if 'table' in PARTS:
    want, got = explicit(), exported()
    vanilla = {item: row for item, row in got.items() if item.startswith('minecraft:')}
    check('table: forty foods and more', len(vanilla) >= 40, True)
    check('table: each has its values', {i: of(r) for i, r in vanilla.items() if of(r) != want.get(i)}, {})
    check('table: all from the data files', {r['source'] for r in vanilla.values()}, {'explicit'})
    check('table: none without', said('dynamicnutrition unassigned')[-1], 'Every food resolves to at least one nutrient.')

if 'derived' in PARTS:
    with open(os.environ['JAVA_EXPORT'], encoding='utf-8') as f:
        java = {row['item']: row for row in csv.DictReader(f) if row['item'].startswith('minecraft:')}
    got = exported()
    columns = NAMES + ['source', 'derived_from']
    for item, row in java.items():
        mine = got.get(item)
        if mine is None or any(mine[c] != row[c] for c in columns):
            print('     %s\n       java    %s\n       horizon %s' % (item, [row[c] for c in columns], mine and [mine[c] for c in columns]))
    same = [i for i, r in java.items() if i in got and all(got[i][c] == r[c] for c in columns)]
    check('derived: as in Java', len(same), len(java))

if 'eat' in PARTS:
    fresh()
    starve()
    put(all=20)
    second()
    before = levels()
    eat('apple')
    after = levels()
    check('eat: an apple', [b - a for a, b in zip(before, after)], explicit()['minecraft:apple'])
    put(all=20)
    run('dynamicnutrition forget')
    gains = []
    for _ in range(3):
        starve()
        put(all=20)
        eat('golden_carrot')
        gains.append(levels()[3] - 20)
    full = explicit()['minecraft:golden_carrot'][3]
    check('eat: the third time is worth less', gains, [full, full, round(full * 0.8)])
    line = said('dynamicnutrition variety', 2)
    check('eat: the meals are remembered', line[-2:] if len(line) > 1 else line, line and [
        'last 3 meal(s), 1 different: ' + ', '.join(['minecraft:golden_carrot'] * 3), 'held food would be worth 60%'][-len(line):])
    run('gamemode creative', 'dynamicnutrition set all 20')
    ctl('wait', 5)
    eat('golden_apple')
    check('eat: nothing in creative', levels(), [20] * 5)

    fresh()
    starve()
    for food, factor in (('bread', None), ('cooked_beef', None)):
        values = explicit()['minecraft:' + food]
        factor = (values[0] * .6 + values[1] * 1.4 + values[2] * 1.4 + values[3] + values[4]) / sum(values)
        plain = {'bread': 6.0, 'cooked_beef': 12.8}[food]
        level, saturation = hunger()
        eat(food)
        now = hunger()
        want = min(saturation + plain * factor, now[0])
        near('eat: %s saturates by its makeup' % food, now[1], want, 1.01)
        print('     %.2f + %.2f -> %.2f (level %d)' % (saturation, plain * factor, now[1], now[0]))
    eat('suspicious_stew')
    run('dynamicnutrition set all 20', 'item replace entity @s weapon.mainhand with rabbit_stew')
    eat('rabbit_stew')
    check('eat: a full stew earns the advancement',
          'have' in said('execute if entity @s[advancements={dynamicnutrition:complete_meal=true}] run say have')[-1], True)

if 'effects' in PARTS:
    fresh()
    base = {name: attribute(name) for name in ('movement_speed', 'attack_damage', 'block_break_speed', 'attack_speed')}
    print('     plain:', base)
    check('effects: none in the middle', effects(), set())
    put(all=100)
    second()
    near('effects: half of Speed', attribute('movement_speed'), base['movement_speed'] * 1.1)
    near('effects: half of Strength', attribute('attack_damage'), base['attack_damage'] + 1.5)
    near('effects: half of Haste', attribute('block_break_speed'), base['block_break_speed'] * 1.1)
    near('effects: and its swing', attribute('attack_speed'), base['attack_speed'] * 1.05)
    check('effects: one icon for all', effects(), {'well_nourished'})
    run('damage @s 10 minecraft:generic')
    ctl('wait', 2)
    print('     health', number('data get entity @s Health'))
    near('effects: a tenth less damage', number('data get entity @s Health'), 11, 0.45)
    run('effect clear @s')
    ctl('wait', 3)
    check('effects: a command does not clear it', effects(), {'well_nourished'})
    eat('milk_bucket')
    check('effects: nor does milk', effects(), {'well_nourished'})
    run('effect give @s instant_health 1 10')
    second()
    run('damage @s 10 minecraft:out_of_world')
    ctl('wait', 2)
    near('effects: the void is not softened', number('data get entity @s Health'), 10, 0.45)
    run('effect give @s instant_health 1 10', 'item replace entity @s weapon.mainhand with air')
    put(all=0)
    second()
    near('effects: half of Slowness', attribute('movement_speed'), base['movement_speed'] * 0.925)
    near('effects: half of Weakness', attribute('attack_damage'), base['attack_damage'] - 2, 1.01)
    near('effects: half of Mining Fatigue', attribute('block_break_speed'), base['block_break_speed'] * 0.65)
    check('effects: the other icon', effects(), {'malnourished'})
    # Half of Hunger is a fifth of a point in sixteen seconds: `data get` cannot show less than a point.
    def drains():
        before = sum(hunger())
        run('tick rate 200')
        ctl('wait', 400)
        run('tick rate 20')
        return before - sum(hunger())
    check('effects: Hunger costs two points in 200 seconds', drains(), 2.0)
    put(carbohydrates=100)
    second()
    check('effects: both icons at once', effects(), {'well_nourished', 'malnourished'})
    put(all=40)
    second()
    check('effects: gone again', effects(), set())
    near('effects: and the speed is plain', attribute('movement_speed'), base['movement_speed'])
    put(all=40)
    put(fat=5)
    second()
    check('effects: the action bar names what is missing', ctl('messages', 1)['actionbar'], 'You are malnourished: low on Fat')
    for name in ('deficient', 'balanced', 'recovered'):
        put(all=100 if name != 'deficient' else 5)
        second()
        run('gamerule send_command_feedback true')
        check('effects: the advancement ' + name, 'have' in said(
            'execute if entity @s[advancements={dynamicnutrition:%s=true}] run say have' % name)[-1], True)

if 'burn' in PARTS:
    fresh()
    run('effect give @s saturation 2 20')
    second(2)
    put(all=100)
    second()
    start = hunger()
    run('effect give @s hunger 10 60')
    for _ in range(5):
        second(2)
        print('     hunger %s, levels %s' % (hunger(), levels()))
    run('effect clear @s')
    end = hunger()
    burned = start[0] + start[1] - end[0] - end[1]
    lost = [100 - v for v in levels()]
    rates = [1.3, 0.9, 0.6, 1.0, 0.8]
    # Between the speed of full nutrients and that of the levels they fell to.
    most = [burned * 0.55 * r for r in rates]
    least = [m * (0.25 + 0.75 * (100 - l) / 100) for m, l in zip(most, lost)]
    print('     %.1f food points burned, lost %s' % (burned, lost))
    check('burn: each falls at its own speed', [a - 1.5 <= l <= m + 1.5 for a, l, m in zip(least, lost, most)], [True] * 5)

    def loses(doing=lambda: None, before=(), after=()):
        run('effect give @s saturation 2 20', *before)
        second(2)
        put(all=50)
        run('effect give @s hunger 6 60')
        for _ in range(6):
            doing()
            ctl('wait', 15)
        run('effect clear @s', *after)
        second()
        lost = [50 - v for v in levels()]
        print('     lost', lost)
        return [l / max(1, sum(lost)) for l in lost]

    still = loses()
    # A pool three deep around the player.
    water = loses(before=('fill -2 201 -2 2 203 2 glass hollow', 'fill -1 201 -1 1 202 1 water'), after=('fill -2 201 -2 2 203 2 air',))
    check('burn: swimming costs carbs and fat', water[0] > still[0] and water[2] > still[2] and water[1] < still[1], True)
    swing = loses(lambda: ctl('attack'))
    check('burn: swinging costs minerals', swing[4] > still[4] * 1.4, True)
    run('fillbiome -8 196 -8 8 212 8 snowy_plains')
    cold = loses()
    check('burn: the cold costs fat', cold[2] > still[2] * 1.3, True)
    run('fillbiome -8 196 -8 8 212 8 desert')
    hot = loses()
    check('burn: the heat costs vitamins', hot[3] > still[3] * 1.3, True)
    roofed = loses(before=('fill -4 206 -4 4 206 4 stone',), after=('fill -4 206 -4 4 206 4 air',))
    check('burn: not under a roof', roofed[3] < hot[3] * 0.85, True)
    run('fillbiome -8 196 -8 8 212 8 plains')

if 'death' in PARTS:
    fresh()
    run('gamerule keep_inventory true', 'spawnpoint @s 0 201 0')
    put(carbohydrates=90, protein=55, fat=30)
    second()
    before = levels()
    run('kill @s')
    ctl('wait', 10)
    ctl('respawn')
    ctl('wait', 40)
    after = levels()
    check('death: takes ten, but not below fifty', (before, after), ([90, 55, 30, 40, 40], [80, 50, 30, 40, 40]))

if 'screens' in PARTS:
    fresh()
    ctl('key', 'n', 'tap')
    ctl('wait', 6)
    check('screens: the key opens the bars', ctl('screen')['screen'] != 'playing', True)
    ctl('key', 'n', 'tap')
    ctl('wait', 6)
    check('screens: and closes them', ctl('screen')['screen'], 'playing')

if 'hud' in PARTS:
    from PIL import Image

    def picture():
        path = os.path.join(tempfile.gettempdir(), 'dn-test-%d.png' % os.getpid())
        ctl('screenshot', path)
        with Image.open(path) as image:
            image = image.convert('RGB')
        os.remove(path)
        return image

    def strip(scale=3):
        """How many of each section's ten pixels are lit, from the middle row of the strip."""
        image = picture()
        width, height = image.size[0] // scale + (image.size[0] % scale > 0), image.size[1] // scale
        left, top = width // 2 + 91 - 56, height - 39 - 7
        row = [image.getpixel(((left + x) * scale + 1, (top + 2) * scale + 1)) for x in range(56)]
        return [[row[1 + n * 11 + x] for x in range(10)] for n in range(5)]

    fresh()
    run('fill -4 200 -4 4 200 4 black_concrete', 'tp @s 0.5 201 0.5 0 90')
    put(all=100)
    second()
    full = strip()
    put(all=0)
    second()
    empty = strip()
    check('hud: the strip fills', [a != b for a, b in zip(full, empty)], [True] * 5)
    put(all=50)
    second()
    half = strip()
    check('hud: five of ten', [[p == f for p, f in zip(h, g)].count(True) >= 5 and h[7] == e[7] for h, g, e in zip(half, full, empty)], [True] * 5)

run('gamerule send_command_feedback true')
print('%d failed%s' % (len(failed), ': ' + ', '.join(failed) if failed else ''))
sys.exit(bool(failed))
