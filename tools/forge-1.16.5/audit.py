"""Verify the storage fixture's imported tasks and persisted progress."""
from pathlib import Path
import re

repo = Path(__file__).resolve().parents[2]
proof = repo / 'docs/evidence/1.16.5'
chapter, = (repo / 'forge-1.16.5/examples/chapters').glob('*.snbt')
ledger, = proof.glob('*-*.snbt')
saved = (proof / chapter.name).read_text()
progress = ledger.read_text().split('task_progress: {')[1].split('}')[0]
completed = ledger.read_text().split('completed: {')[1].split('}')[0]
events = (proof / 'storage.log.txt').read_text()
if not __debug__:
    raise SystemExit('Run without -O')
assert 'Saved the game' in events and 'Stopping server' in events
assert 'tick=292 input=1300 output=1300' in events and 'tick=312 input=0 output=0' in events
tasks = chapter.read_text().split('tasks: [{')[1:]
assert len(tasks) in (2, 4)
for section in tasks:
    task = section.split('}]')[0]
    code = re.search(r'id: "([A-F0-9]{16})"', task)[1]
    metric = re.search(r'type: "([^"]+)"', task)[1]
    amount = re.search(r'count: (\d+)L', task)[1]
    assert f'EXAMPLE {code} {metric.split(":")[1]} progress={amount} other=0' in events
    assert re.search(rf'\b{code}: {amount}\b', progress) and f'{code}:' in completed
    stored = saved.split(f'id: "{code}"')[1].split('}]')[0]
    for field in ('type', 'output', 'scope', 'count'):
        assert re.search(rf'{field}: (.*)', task)[0] in stored
    print('PASS', code, metric, amount)
assert re.findall(r'P2P_CHECK tick=(\d+ prior=\d/\d outputs=\d/\d channels=\d/\d)', events) == [
    '200 prior=1/1 outputs=1/0 channels=1/0',
    '300 prior=0/0 outputs=0/0 channels=0/0',
    '400 prior=1/1 outputs=1/0 channels=1/0']
assert 'P2P_CHECK PASS' in events
assert re.findall(r'AE_DELIVERY offeredTotal=(\d+) accepted=(\d+)', events) == [('4','1'),('8','2')]*2
assert re.findall(r'AE_DEPENDENCY (.*)', events) == [
    'prerequisite=3 unlocked=true dependent=0 parallel=1',
    'secondJob=true dependent=1 parallel=2 accepted=6 other=0']
print('PASS canonical tunnel outputs, frequency changes and two-job prerequisite')
assert re.findall(r'AE_EXTERNAL (.*)', events) == [
    'dispatched=1 cancelled=true jobs=0 delivery=0',
    'dispatched=2 manual=1 replay=0 jobs=1 delivery=1 assembly=0 other=0']
print('PASS processing pattern cancellation, simulation, manual supply and replay')

wireless = (proof / 'wireless/events.txt').read_text()
assert 'Connected to a modded server' in wireless and 'WeftA joined the game' in wireless
assert re.findall(r'WIRELESS ae2 tick=\d+ player=7bbdb0b1-1967-335b-be5d-3c1a10fe3328 menu=(\w+) active=(\d+) other=(\d+)',wireless) == [
    ('PlayerContainer','0','0'), ('WirelessTermContainer','1','0'), ('WirelessTermContainer','1','0'), ('PlayerContainer','0','0')]
assert 'WIRELESS ae2 PASS' in wireless and 'Saved the game' in wireless and 'Stopping server' in wireless
print('PASS live WirelessTermContainer and control network')

assert re.findall(r'AE_TARGETS tick=(\d+) buses=2 targets=(\d+)', events) == [
    ('100', '1'), ('160', '0'), ('210', '1')]
assert re.findall(r'AE_AMBIGUOUS tick=(\d+) item_stock=unavailable', events) == ['100', '210']
print('PASS shared barrel, removal and replacement')

assert 'AE_CELLS matched=1 mismatched=0 invalid=16' in events
assert re.findall(r'AE_TOPOLOGY (.*)', events) == [
    'tick=305 joined=false detached=unavailable', 'tick=390 joined=true detached=unavailable']
assert re.findall(r'AE_STARTED (.*)', events) == [
    'prerequisite=1/128 dependent=0 parallel=1', 'prerequisite=2/128 dependent=1 parallel=2']
print('PASS cell validation, grid split and partial prerequisite')
