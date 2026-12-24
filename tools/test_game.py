"""Play the mod's rules in a running game and compare what happens with what should.

Start the game first, with a control socket and cheats, then:
    py -3 tools/test_game.py <horizon-ctl> <socket> [part ...]

`table` checks every food's values, `eat` meals and variety, `effects` what each level does, `burn` how
hunger empties the nutrients, `death` dying, `screens` the bars, the finder and the browser, `hud` the
strip's pixels (both need Pillow and a 1280x720 window), `settings` the settings page,
`looks` tooltips and the fog, `ketosis` a day without carbs. All when none is named. Parts can run at the same
time in clients of their own. `mods` and `derived` only run when named. `mods` eats
foods of the Farmer's Delight family, Roots Classic and Realistic Survival, whichever are installed. `derived` needs a data pack that empties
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
PARTS = sys.argv[3:] or ['table', 'eat', 'effects', 'burn', 'death', 'screens', 'hud', 'settings', 'looks', 'ketosis']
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


if {'screens', 'hud', 'looks'} & set(PARTS):
    ctl('options-set', 'textBackgroundOpacity', 0)  # The chat's dark box lies over the hunger bar.
    ctl('options-set', 'tutorialStep', 'none')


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
    run('item replace entity @s weapon.mainhand with golden_carrot')
    line = said('dynamicnutrition variety', 2)
    check('eat: the meals are remembered', line, [
        'last 3 meal(s), 1 different: ' + ', '.join(['minecraft:golden_carrot'] * 3), 'held food would be worth 60%'])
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
    starve()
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

TEXTURES = os.path.join(MOD, 'assets', 'dynamicnutrition', 'textures', 'gui')
SCALE = 3


class Shot:
    """A screenshot, read in GUI pixels."""

    def __init__(self):
        from PIL import Image
        path = os.path.join(tempfile.gettempdir(), 'dn-test-%d.png' % os.getpid())
        ctl('screenshot', path)
        with Image.open(path) as image:
            self.image = image.convert('RGB')
        os.remove(path)
        self.size = [-(-side // SCALE) for side in self.image.size]

    def at(self, x, y):
        return self.image.getpixel((x * SCALE + 1, y * SCALE + 1))

    def shows(self, texture, x, y, box):
        """How many of the texture's solid pixels in `box` (left, top, width, height) are at x, y, as a share."""
        left, top, width, height = box
        same = solid = 0
        for v in range(height):
            for u in range(width):
                *want, alpha = texture.getpixel((left + u, top + v))
                if alpha == 255:
                    solid += 1
                    same += all(abs(a - b) < 3 for a, b in zip(self.at(x + u, y + v), want))
        return same / max(1, solid)


def texture(name):
    from PIL import Image
    with Image.open(os.path.join(TEXTURES, name + '.png')) as image:
        return image.convert('RGBA')


def filled(length, level):
    return int(length * min(level, 100) / 100 + 0.5)


def open_screen(key='n'):
    ctl('key', key, 'tap')
    ctl('wait', 6)


def screen():
    return ctl('screen')['screen']


def bars(shot):
    """Where the bars' screen is: its left edge, from the back arrow, and the bars' left end."""
    arrows, art = texture('arrows'), texture('bars')
    top = (shot.size[1] - 139) // 2
    for left in range(60, 160):
        if shot.shows(arrows, left + 8, top + 8, (0, 0, 10, 8)) == 1:
            for x in range(left + 50, left + 130):
                if shot.shows(art, x, top + 21 + 8, (0, 5, 5, 5)) == 1:
                    return left, top, x
    return None


def pick(x, y, button=''):
    ctl('click-at', x, y, *([button] if button else []))
    ctl('wait', 4)


if 'screens' in PARTS:
    fresh()
    # Their notices would lie over the finder.
    run('advancement grant @s through dynamicnutrition:root')
    ctl('wait', 220)
    want = [73, 42, 96, 18, 60]
    put(**dict(zip(NAMES, want)))
    open_screen()
    check('screens: the key opens the bars', screen(), 'mod')
    shot, art = Shot(), texture('bars')
    found = bars(shot)
    check('screens: the back arrow and the bars are there', found is not None, True)
    left, top, x = found
    shown = levels()
    marks = {n: [int(101 * line / 100 + 0.5) for line in lines] for n, lines in enumerate(
        [(22, 64), (35, 75), (8, 45), (30, 78), (12, 58)])}
    right = []
    for n, level in enumerate(shown):
        y, full = top + 21 + n * 22 + 8, filled(101, level)
        same = True
        for u in range(101):
            if u in marks[n]:
                continue
            row = n * 10 + (5 if u < full else 0)
            same &= shot.shows(art, x + u, y, (u, row, 1, 5)) == 1
        right.append(same)
    check('screens: every bar is as long as its level', right, [True] * 5)
    low = [shot.at(x + marks[n][0], top + 21 + n * 22 + 10) for n in range(5)]
    check('screens: a line that is reached is white', [c == (255, 255, 255) for c in low], [level >= line for level, line in zip(shown, (22, 35, 8, 30, 12))])
    open_screen()
    check('screens: the key closes them', screen(), 'playing')

    ctl('open-inventory')
    ctl('wait', 5)
    side = [(shot.size[0] - 176) // 2, (shot.size[1] - 166) // 2]
    pick(side[0] + 167, side[1] + 8)
    check('screens: the button on the inventory opens them', (screen(), bars(Shot()) is not None), ('mod', True))
    ctl('key', 'esc', 'tap')
    ctl('wait', 5)
    check('screens: and Escape goes back to it', screen(), 'inventory')
    ctl('close')
    ctl('wait', 5)

    open_screen()
    star, crate, arrows = texture('star'), texture('crate'), texture('arrows')
    panel = 2 * (shot.size[0] // 2 - left)
    # The question mark, on the right.
    pick(shot.size[0] - left - 12, top + 11)
    wide, high = shot.size
    f_left, f_top = (wide - 270) // 2, (high - 215) // 2

    def finder():
        """Which button is lit, and how many rows are listed, by the icons' column."""
        s = Shot()
        lit = s.shows(star, f_left + 270 - 8 - 9, f_top + 7, (10, 0, 9, 9)) == 1
        dim = s.shows(star, f_left + 270 - 8 - 9, f_top + 7, (0, 0, 9, 9)) == 1
        return s, 'best' if lit else 'nutrient' if dim else None

    s, which = finder()
    check('screens: the question mark opens "best for me"', which, 'best')
    check('screens: with the crate beside it', s.shows(crate, f_left + 270 - 8 - 9 - 4 - 8, f_top + 7, (0, 0, 8, 9)), 1.0)
    chips = [f_left + 262 - (5 - n) * 20 - (4 - n) * 4 for n in range(5)]
    pick(chips[1] + 10, f_top + 21 + 8)
    s, which = finder()
    check('screens: a chip picks its nutrient', which, 'nutrient')

    def pips(shot, row):
        """The heights of a row's five pips."""
        colours = [(0xCC, 0x66, 0), (0xB2, 0, 0), (0xD8, 0xD8, 0), (0, 0xC8, 0), (0, 0x51, 0xF2)]
        end = f_left + 270 - 8 - 3 - 4
        bottom = f_top + 45 + row * 18 + 16
        return [sum(shot.at(end - 20 + n * 4 + 1, bottom - 1 - y) == c for y in range(14)) for n, c in enumerate(colours)]

    values = explicit()
    known = exported()
    foods = {i: v for i, v in values.items() if i in known}
    best = sorted((v[1] for v in foods.values()), reverse=True)
    s = Shot()
    check('screens: the most protein first', [pips(s, r)[1] for r in range(9)], [min(14, int(14 * v / 32 + 0.5)) for v in best[:9]])
    ctl('scroll-at', f_left + 60, f_top + 100, -3)
    ctl('wait', 3)
    s = Shot()
    check('screens: the wheel moves the list', [pips(s, r)[1] for r in range(9)], [min(14, int(14 * v / 32 + 0.5)) for v in best[3:12]])
    pick(f_left + 40, f_top + 21 + 10)
    ctl('type', 'baked')
    ctl('wait', 4)
    s = Shot()
    potato = [min(14, int(14 * v / 32 + 0.5)) for v in values['minecraft:baked_potato']]
    check('screens: the search leaves one', (pips(s, 0), pips(s, 1)), (potato, [0] * 5))
    ctl('key', 'n', 'tap')
    ctl('wait', 4)
    check('screens: a letter is typed, not a key', screen(), 'mod')
    pick(f_left + 8 + 4, f_top + 8 + 4)
    check('screens: the arrow goes back to the bars', bars(Shot()) is not None, True)
    pick(shot.size[0] - left - 12, top + 11)
    pick(f_left + 270 - 8 - 9 - 4 - 4, f_top + 11)
    s, which = finder()
    check('screens: the crate opens the browser', (screen(), which), ('mod', None))
    scores = sorted(foods.values(), key=lambda v: -sum(v))
    check('screens: the richest food first', pips(s, 0), [min(14, int(14 * v / 32 + 0.5)) for v in scores[0]])
    ctl('key', 'e', 'tap')
    # Off the crate, whose tooltip lies over the star.
    ctl('scroll-at', f_left + 60, f_top + 150, 1)
    ctl('wait', 4)
    check('screens: the inventory key goes back a page', finder()[1], 'best')
    pick(f_left + 40, f_top + 21 + 10)
    ctl('key', 'esc', 'tap')
    ctl('wait', 5)
    check('screens: Escape closes them all, while typing too', screen(), 'playing')

if 'hud' in PARTS:
    art = texture('strip')

    def strip(air=int(os.environ.get('ROWS_ABOVE', 0))):
        """For each nutrient, how many of its ten pixels are filled and how many the meal would add."""
        shot = Shot()
        left, top = shot.size[0] // 2 + 91 - 56, shot.size[1] - 39 - 7 - 10 * air
        rows = []
        for n in range(5):
            x = 1 + n * 11
            of = lambda row: [shot.shows(art, left + x + u, top, (x + u, row * 5, 1, 5)) == 1 for u in range(10)]
            rows.append((sum(of(n + 1)), sum(of(6))))
        return rows

    fresh()
    # Its line in the chat would lie over the strip.
    run('advancement grant @s through dynamicnutrition:root')
    ctl('wait', 220)
    want = [100, 0, 50, 73, 26]
    put(**dict(zip(NAMES, want)))
    second()
    check('hud: the strip shows the levels', [now for now, _ in strip()], [filled(10, level) for level in levels()])
    run('dynamicnutrition set all 20', 'item replace entity @s weapon.mainhand with cooked_beef')
    ctl('wait', 6)
    now, meal = levels(), explicit()['minecraft:cooked_beef']
    check('hud: the food in hand is shown on it', strip(), [(filled(10, l), filled(10, l + m) - filled(10, l)) for l, m in zip(now, meal)])
    run('item replace entity @s weapon.mainhand with air', 'gamemode creative')
    ctl('wait', 6)
    check('hud: none in creative', strip(), [(0, 0)] * 5)
    run('gamemode survival')

def widgets():
    time.sleep(0.25)  # `wait` counts ticks, and there are none while the options are open.
    return {w['id']: w for w in ctl('ui')['widgets'] if w['kind'] in ('slider', 'button') and w.get('label')}


def settings(**wanted):
    """Change the settings whose ids start with these names, as a player would. A slider is moved to a share
    of its length, a button is clicked. Returns every label seen on the page."""
    wanted = {name.replace('_', '-'): value for name, value in wanted.items()}
    ctl('options', 'mods')
    time.sleep(0.25)
    ctl('click', 'dynamic-nutrition')
    time.sleep(0.25)
    ctl('click', 'config')
    shown = {}
    for _ in range(40):
        page = widgets()
        shown.update({name: w['label'] for name, w in page.items() if ': ' in w['label']})
        for name, w in page.items():
            for want in [want for want in wanted if name.startswith(want) and w['bounds'][1] < 190]:
                share = wanted.pop(want)
                ctl('click', name) if share is None else ctl('set', name, share)
                shown[name] = widgets()[name]['label']
        ctl('scroll-at', 200, 120, -3)
        if widgets().keys() == page.keys():
            break
    ctl('click', 'done')
    for _ in range(5):
        if screen() == 'playing':
            break
        ctl('key', 'esc', 'tap')
        time.sleep(0.25)
    if wanted:
        raise SystemExit('no setting for %s' % ', '.join(wanted))
    return shown


def drained(ticks=600):
    """Food points that a steady Hunger effect takes."""
    run('effect give @s saturation 1 20')
    second(2)
    before = sum(hunger())
    run('effect give @s hunger %d 20' % (ticks // 20), 'tick rate 100')
    ctl('wait', ticks // 5 + 5)
    run('tick rate 20')
    return before - sum(hunger())


if 'settings' in PARTS:
    fresh()
    put(all=50)
    put(fat=30)
    plain = drained()
    labels = settings(hunger_drain_speed=(200 - 10) / 190, speed_strength=1.0, weakness_strength=0)
    check('settings: thirty-two, each with a text', (len(labels), [t for t in labels.values() if 'dynamicnutrition' in t]), (32, []))
    print('     ' + '; '.join(labels.values())[:900])
    double = drained()
    settings(hunger_drain_speed=(50 - 10) / 190)
    half = drained()
    print('     drained: plain %s, at 200%% %s, at 50%% %s' % (plain, double, half))
    # Food shows in whole points, so twice a reading can be two off.
    check('settings: hunger drains twice as fast', abs(double - 2 * plain) <= 2, True)
    check('settings: and half as fast', abs(half - plain / 2) <= 1, True)
    base = attribute('attack_damage')
    put(all=100)
    second()
    near('settings: the whole of Speed', attribute('movement_speed'), 0.12)
    put(protein=0)
    second()
    near('settings: no Weakness', attribute('attack_damage'), base)
    settings(nutrient_effects=None, hunger_drain_speed=90 / 190, speed_strength=0.5, weakness_strength=0.5)
    second()
    check('settings: no effects at all', (effects(), attribute('movement_speed') < 0.1001), (set(), True))
    settings(nutrient_effects=None)
    second()
    near('settings: back to half of Speed', attribute('movement_speed'), 0.11)

if 'looks' in PARTS:
    COLOURS = {'carbohydrates': (0xFF, 0x9A, 0x3C), 'protein': (0xFF, 0x55, 0x55), 'fat': (0xFF, 0xFF, 0x55),
               'vitamins': (0x55, 0xFF, 0x55), 'minerals': (0x55, 0xAA, 0xFF)}

    def written(shot):
        """The nutrients whose text colour is on the screen."""
        data = shot.image.tobytes()
        seen = {}
        for pixel in zip(*[iter(data)] * 3):
            seen[pixel] = seen.get(pixel, 0) + 1
        return {n for n, c in COLOURS.items() if seen.get(c, 0) > 60}

    fresh()
    run('advancement grant @s through dynamicnutrition:root', 'gamerule send_command_feedback false')
    ctl('wait', 220)
    wide, high = Shot().size
    slot = ((wide - 176) // 2 + 8 + 8, (high - 166) // 2 + 142 + 8)
    for item in ('rabbit_stew', 'honey_bottle', 'stone'):
        run('item replace entity @s hotbar.0 with ' + item)
        ctl('open-inventory')
        ctl('scroll-at', *slot, 1)
        ctl('wait', 5)
        want = {n for n, v in zip(NAMES, explicit().get('minecraft:' + item, [0] * 5)) if v > 0}
        check('looks: the tooltip of ' + item, written(Shot()), want)
        ctl('close')
        ctl('wait', 3)
    run('clear @s', 'tp @s 0.5 201 0.5 0 -30')

    def sky():
        second()
        pixel = Shot().at(100, 60)
        return sum(pixel)
    put(vitamins=50)
    clear = sky()
    put(vitamins=0)
    dark = sky()
    put(vitamins=50)
    print('     sky %d, without vitamins %d, after %d' % (clear, dark, sky()))
    check('looks: too few vitamins darken the view', dark < clear * 0.5, True)

if 'ketosis' in PARTS:
    fresh()
    put(carbohydrates=10, fat=100)
    run('tick sprint 23000')
    time.sleep(12)
    for _ in range(40):
        ctl('wait', 10)
        if 'sprint' in ' '.join(ctl('messages', 3)['chat']).lower() and 'completed' in ' '.join(ctl('messages', 3)['chat']).lower():
            break
    put(carbohydrates=10, fat=100)
    second()
    check('ketosis: not before the twenty minutes', abs(attribute('movement_speed') - 0.0925) < 0.001, True)
    run('tick sprint 1400')
    time.sleep(4)
    second()
    near('ketosis: few carbs no longer slow the player', attribute('movement_speed'), 0.1)
    # Still malnourished, or that message would take this one's place.
    put(protein=5)
    second()
    put(carbohydrates=40)
    second()
    check('ketosis: carbs end it', ctl('messages', 1)['actionbar'], 'Your body is back on carbs')

if 'mods' in PARTS:
    # Whole meals of other mods: eaten, they add what the table says, and keep their own effects.
    table = exported()
    foods = [i for i in ('farmersdelight:hamburger', 'farmersdelight:apple_pie_slice', 'expandeddelight:cheese_slice', 'ends_delight:chorus_fruit_grain',
                         'nethersdelight:ground_strider', 'oceansdelight:fugu_slice', 'rootsclassic:elderberry', 'realistic_survival:cheese') if i in table]
    check('mods: there are some', len(foods) > 0, True)
    for item in foods:
        fresh()
        starve()
        put(all=20)
        run('item replace entity @s weapon.mainhand with ' + item)
        ctl('wait', 5)
        ctl('use-item', '--hold', 2.2)
        ctl('wait', 5)
        # Hunger may burn a point meanwhile.
        gained, want = [v - 20 for v in levels()], of(table[item])
        check('mods: ' + item, all(w - 1 <= g <= w for g, w in zip(gained, want)) or (gained, want), True)

run('gamerule send_command_feedback true')
print('%d failed%s' % (len(failed), ': ' + ', '.join(failed) if failed else ''))
sys.exit(bool(failed))
