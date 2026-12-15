"""Downloads Minecraft's font, tooltip sprites and the sounds the edit uses, from Mojang's public servers."""
import io, json, os, sys, urllib.request, zipfile

VERSION = '26.3'
SOUNDS = ['random/click', 'item/book/open_flip1', 'item/bundle/drop_contents1', 'block/amethyst/shimmer', 'block/chest/open_locked',
          'mob/villager/no1', 'entity/witch/celebrate', 'random/pop', 'dig/cloth1', 'random/levelup',
          'random/orb', 'note/bell', 'block/amethyst/resonate1', 'random/fizz', 'mob/slime/big1']


def get(url):
    with urllib.request.urlopen(url, timeout=60) as r:
        return r.read()


def main(out):
    os.makedirs(os.path.join(out, 'sfx'), exist_ok=True)
    manifest = json.loads(get('https://piston-meta.mojang.com/mc/game/version_manifest_v2.json'))
    v = next(x for x in manifest['versions'] if x['id'] == VERSION)
    meta = json.loads(get(v['url']))
    jar = zipfile.ZipFile(io.BytesIO(get(meta['downloads']['client']['url'])))
    for src, dst in [('assets/minecraft/textures/font/ascii.png', 'ascii.png'),
                     ('assets/minecraft/textures/gui/sprites/tooltip/background.png', 'tt_background.png'),
                     ('assets/minecraft/textures/gui/sprites/tooltip/frame.png', 'tt_frame.png')]:
        open(os.path.join(out, dst), 'wb').write(jar.read(src))
    index = json.loads(get(meta['assetIndex']['url']))['objects']
    for s in SOUNDS:
        key = 'minecraft/sounds/' + s + '.ogg'
        if key not in index:
            print('missing', key); continue
        h = index[key]['hash']
        data = get(f'https://resources.download.minecraft.net/{h[:2]}/{h}')
        name = s.replace('/', '_')
        open(os.path.join(out, 'sfx', name + '.ogg'), 'wb').write(data)
    print('assets ok')


if __name__ == '__main__':
    main(sys.argv[1])
