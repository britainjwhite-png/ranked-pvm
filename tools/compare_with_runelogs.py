"""
Check Ranked PvM's room recordings against Combat Logger, room by room.

Combat Logger is a separate RuneLite plugin that uploads raids to runelogs.com. If you raid with both
plugins on, this script compares what each one recorded for you in every room.

    python3 tools/compare_with_runelogs.py --rsn "Your Name" --rooms <folder> <runelogs raid id> [<raid id> ...]

<folder> is .runelite/plugin-data/ranked-pvm/tfa (where Ranked PvM saves each room).
A raid id is the long id at the end of a runelogs raid link, e.g. https://runelogs.com/encounter/<raid id>.
Raids are matched to recordings by room name and order, so pass the raids oldest first.

It needs only Python 3 and an internet connection; nothing is uploaded.
"""
import argparse, glob, json, os, urllib.request

API = 'https://api.runelogs.com'
HEAL = 6  # RuneLite's HitsplatID.HEAL


def get(path):
    req = urllib.request.Request(API + path, headers={'User-Agent': 'ranked-pvm compare_with_runelogs.py'})
    with urllib.request.urlopen(req, timeout=60) as r:
        return json.load(r)


def runelogs_room(fight, rsn):
    ev = get('/encounter/' + fight['id'])
    ev = ev.get('fight', ev)['data']
    end = max(e['tick'] for e in ev if e['type'] == 'Fractured Archive Challenge Complete')
    start = end - fight['officialDurationTicks']
    src = lambda e: (e.get('source') or {}).get('name')
    tgt = lambda e: e.get('target') or {}
    win = [e for e in ev if start <= e['tick'] <= end]
    dealt = [e for e in win if e['type'] == 'Damage' and src(e) == rsn and tgt(e).get('isPlayer') is False]
    taken = [e for e in win if e['type'] == 'Damage' and tgt(e).get('name') == rsn and 'HEAL' not in (e.get('hitsplatName') or '')]
    # runelogs logs special attack ENERGY each time it changes; a spec used is a drop in energy
    sp = [e for e in ev if e['type'] == 'Special Attack' and src(e) == rsn and e['tick'] <= end]
    specs = [b for a, b in zip(sp, sp[1:]) if b['specialAttack'] < a['specialAttack'] and b['tick'] >= start]
    deaths = [e for e in win if e['type'] == 'Death' and tgt(e).get('name') == rsn]
    return dict(ticks=fight['officialDurationTicks'], damage=sum(e['damageAmount'] for e in dealt), hits=len(dealt),
                taken=sum(e['damageAmount'] for e in taken), specs=len(specs), deaths=len(deaths))


def plugin_room(p):
    """The recording, totalled the way the current plugin does it (trimToOfficialTime)."""
    m, s = p['officialDuration'].split(':')
    ticks = round((int(m) * 60 + float(s)) / 0.6)
    start = p['lastTick'] - ticks
    hits = [h for h in p['hits'] if h[0] >= start]
    taken = [h for h in p['hitsTaken'] if h[0] >= start]
    typed = all(len(h) > 2 for h in taken)  # recordings from before 29 Dec 11:30 did not save the hitsplat type
    return dict(ticks=ticks, damage=sum(h[2] for h in hits), hits=len(hits),
                taken=sum(h[1] for h in taken if h[2] != HEAL) if typed else None,
                specs=len([x for x in p['specs'] if x[0] >= start]), deaths=p['deaths'])


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--rsn', required=True)
    ap.add_argument('--rooms', required=True)
    ap.add_argument('raids', nargs='+')
    a = ap.parse_args()
    rec = [json.load(open(f)) for f in sorted(glob.glob(os.path.join(a.rooms, '*.json'))) if 'incomplete' not in f]
    used = set()
    keys = ['ticks', 'damage', 'hits', 'taken', 'specs', 'deaths']
    print('raid      room                    ' + '  '.join(k.rjust(13) for k in keys))
    for raid in a.raids:
        g = get('/encounter/' + raid)
        for fight in g['fights']:
            p = next((i for i, r in enumerate(rec) if i not in used and r['room'] == fight['name']), None)
            if p is None:
                print(raid[:8], fight['name'], ': no recording found')
                continue
            used.add(p)
            mine, theirs = plugin_room(rec[p]), runelogs_room(fight, a.rsn)
            cells = []
            for k in keys:
                cells.append((str(mine[k]) if mine[k] == theirs[k] else '%s vs %s' % ('-' if mine[k] is None else mine[k], theirs[k])).rjust(13))
            print(raid[:8].ljust(10) + fight['name'][:22].ljust(24) + '  '.join(cells))
    print('\nOne number = both agree. "a vs b" = Ranked PvM, then Combat Logger.')


if __name__ == '__main__':
    main()
