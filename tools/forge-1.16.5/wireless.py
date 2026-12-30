"""Run two instrumented 1.16.5 storage adapters against one real mapped Forge client."""
from pathlib import Path
import hashlib
import json
import os
import shutil
import subprocess
import sys
import time
import uuid

template, launcher, core, ae, rs, root = map(lambda p: Path(p).resolve(), sys.argv[1:])
if not __debug__ or 'eula=true' not in (template/'eula.txt').read_text().splitlines():
    raise SystemExit('Use an EULA-accepted server template and run without -O')
root.mkdir()
server = root/'server'
client = root/'WeftA'
(server/'mods').mkdir(parents=True)
(client/'mods').mkdir(parents=True)
(server/'libraries').symlink_to(template/'libraries',target_is_directory=True)
for name in ('eula.txt','forge-1.16.5-36.2.42.jar','minecraft_server.1.16.5.jar'):
    shutil.copy(template/name,server)
for jar in (template/'mods').glob('*.jar'):
    if jar.name.startswith(('ftb-', 'architectury-', 'item-filters-', 'AE2.jar', 'Refined-Storage.jar')):
        shutil.copy(jar, server/'mods')
java = Path(os.environ['JAVA8'])/'bin/java'
for build in (core,ae,rs):
    jar, = (build/'build/libs').glob('*0.0.1.jar')
    shutil.copy(jar,server/'mods')
    if build != core:
        subprocess.run([java.with_name('jar'),'cf',client/'mods'/jar.name,'-C',build/'build/classes/java/main','.',
                        '-C',build/'build/resources/main','.'],check=True)
for prefix in ('appliedenergistics2-', 'refined-storage-'):
    jar, = (launcher/'mapped').glob(prefix+'*mapped*.jar')
    shutil.copy(jar,client/'mods')
(server/'server.properties').write_text("""server-ip=127.0.0.1
server-port=25737
online-mode=false
view-distance=3
level-type=flat
generator-settings={"biome":"minecraft:plains","layers":[{"block":"minecraft:bedrock","height":1},{"block":"minecraft:dirt","height":2},{"block":"minecraft:grass_block","height":1}],"structures":{"structures":{}}}
generate-structures=false
level-seed=1048576
spawn-protection=0
enable-rcon=false
enable-query=false
""")
(server/'config').mkdir()
(server/'config/fml.toml').write_text('versionCheck = false\n')
(client/'options.txt').write_text('tutorialStep:none\nrenderDistance:3\nmaxFps:25\nenableVsync:false\nguiScale:2\n')
common = [java, '-XX:ActiveProcessorCount=2', '-XX:TieredStopAtLevel=1',
          '-Dhttp.proxyHost=127.0.0.1', '-Dhttp.proxyPort=1',
          '-Dhttps.proxyHost=127.0.0.1', '-Dhttps.proxyPort=1', '-Dhttp.nonProxyHosts=127.*|localhost']
cfg = json.loads((launcher/'client.json').read_text())
for where,key in [(cfg,'cp'),(cfg['env'],'MOD_CLASSES')]:
    for src in ['classes/java/main','resources/main']:
        where[key] = where[key].replace(str(launcher/'build'/src), str(core/'build'/src))
offline = uuid.UUID(bytes=hashlib.md5(b'OfflinePlayer:WeftA').digest(),version=3)
processes = []

def start(folder, args, env=None):
    environment = {k:os.environ[k] for k in ('PATH','HOME','DISPLAY','LANG','XAUTHORITY') if k in os.environ}
    environment.update(LIBGL_ALWAYS_SOFTWARE='1', LP_NUM_THREADS='1', ALSOFT_DRIVERS='null')
    environment.update(env or {})
    with (root/(folder.name+'.log')).open('wb') as log:
        proc = subprocess.Popen(common+args,cwd=folder,stdout=log,stderr=subprocess.STDOUT,
                                stdin=subprocess.PIPE,env=environment)
        processes.append(proc)
        return proc

def wait_for(*tokens):
    end = time.monotonic()+540
    while time.monotonic()<end:
        data = (root/'server.log').read_text()
        if all(t in data for t in tokens): return
        if any(proc.poll() is not None for proc in processes) or 'Encountered an unexpected exception' in data:
            raise RuntimeError('Process failed before '+str(tokens))
        time.sleep(.5)
    raise TimeoutError(tokens)

try:
    host=start(server,['-Xmx960m','-Dquestweft.wireless=true','-jar','forge-1.16.5-36.2.42.jar','nogui'])
    wait_for('Done (')
    reader=start(client,['-Xmx1280m']+cfg['vm']+['-cp',cfg['cp'],cfg['main']]+cfg['args']+
                 ['--username','WeftA','--uuid',str(offline),'--accessToken','0','--server','127.0.0.1',
                  '--port','25737','--width','800','--height','480'],cfg['env'])
    wait_for('WIRELESS ae2 PASS','WIRELESS refined_storage PASS')
    host.communicate(b'save-all flush\nstop\n',timeout=60)
    assert host.returncode==0
    print('WIRELESS_PASS',root)
finally:
    for proc in processes[::-1]:
        if proc.poll() is None:
            proc.terminate()
            proc.wait(30)
