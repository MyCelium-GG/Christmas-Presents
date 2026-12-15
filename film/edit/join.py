"""Collects the clips from all job artifacts and joins split pieces (shot.00000.mp4, shot.00240.mp4, ...) into shot.mp4."""
import glob, os, re, shutil, subprocess, sys

src, dst = sys.argv[1], sys.argv[2]
os.makedirs(dst, exist_ok=True)
pieces = {}
for f in glob.glob(os.path.join(src, '**', '*.mp4'), recursive=True):
    name = os.path.basename(f)
    m = re.match(r'(.+)\.(\d{5})\.mp4$', name)
    if m:
        pieces.setdefault(m.group(1), []).append((int(m.group(2)), f))
    else:
        shutil.copy(f, os.path.join(dst, name))
        csv = f[:-4] + '.csv'
        if os.path.exists(csv): shutil.copy(csv, os.path.join(dst, name[:-4] + '.csv'))
for shot, parts in pieces.items():
    parts.sort()
    lst = os.path.join(dst, shot + '.txt')
    with open(lst, 'w') as l:
        for _, f in parts: l.write("file '%s'\n" % os.path.abspath(f))
    subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-f', 'concat', '-safe', '0', '-i', lst, '-c', 'copy', os.path.join(dst, shot + '.mp4')], check=True)
    rows = ['frame,cursor_x,cursor_y,cursor,click']
    for _, f in parts:
        c = f[:-4] + '.csv'
        if os.path.exists(c): rows += open(c).read().splitlines()[1:]
    open(os.path.join(dst, shot + '.csv'), 'w').write('\n'.join(rows) + '\n')
    os.remove(lst)
    print('joined', shot, len(parts), 'pieces')
