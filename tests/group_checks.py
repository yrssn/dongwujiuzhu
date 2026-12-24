"""Multi-animal reports, batch claiming, privacy and concurrent ownership."""
from concurrent.futures import ThreadPoolExecutor


def run_group_checks(call, check, admin, citizen, volunteer, second):
    def act(oid, name, token=admin, **kw):
        return call(f'/orders/{oid}/actions', 'POST', dict(action=name, **kw), token)

    body = dict(animals=[dict(animal='猫', quantity=1), dict(animal='狗', quantity=2)],
                description='同一现场测试', address='测试地点', contact='保密联系方式')
    count = len(call('/orders', token=citizen)[1])
    bad = dict(body, animals=[dict(animal='猫', quantity=1), dict(animal='狗', quantity=0)])
    check(call('/reports', 'POST', bad, citizen)[0] == 400, 'invalid animal row rejected')
    check(len(call('/orders', token=citizen)[1]) == count, 'invalid grouped report rolls back every child')
    status, result = call('/reports', 'POST', body, citizen)
    rows = result['orders']
    ids = [x['id'] for x in rows]
    check(status == 200 and len(rows) == 2 and rows[0]['groupId'] == rows[1]['groupId'] and rows[0]['groupSize'] == 2, 'group creates linked animal orders')
    check(call(f'/orders/{ids[0]}', token=citizen)[1]['order']['groupId'] == rows[0]['groupId'], 'group association persisted on detail')
    check(call('/hall', token=citizen)[0] == 403 and call('/hall/claim', 'POST', {'ids': ids}, citizen)[0] == 403, 'citizen cannot browse or claim volunteer hall')
    check(not set(ids) & {x['id'] for x in call('/hall', token=volunteer)[1]}, 'pending reports hidden from hall')
    check(call('/hall/claim', 'POST', {'ids': ids}, volunteer)[0] == 409, 'unreviewed reports cannot be claimed')
    for oid in ids: act(oid, 'APPROVE')
    hall = call('/hall', token=volunteer)[1]
    item = next(x for x in hall if x['id'] == ids[0])
    check(not {'contact', 'reporterId', 'photos'} & item.keys(), 'hall omits private contact and identity fields')
    check(call(f'/orders/{ids[0]}', token=volunteer)[0] == 403, 'unclaimed full detail remains private')
    check(call('/hall/claim', 'POST', {'ids': [ids[0], ids[0]]}, volunteer)[0] == 400, 'duplicate claim IDs rejected')
    me = call('/me', token=volunteer)[1]
    call('/me', 'PUT', dict(me, available=0), volunteer)
    check(call('/hall/claim', 'POST', {'ids': ids}, volunteer)[0] == 400, 'unavailable volunteer cannot claim')
    call('/me', 'PUT', dict(me, available=1), volunteer)
    check(call('/hall/claim', 'POST', {'ids': [ids[1]]}, second)[0] == 200, 'second volunteer claims one child')
    notices_before = len(call('/messages', token=citizen)[1])
    check(call('/hall/claim', 'POST', {'ids': ids}, volunteer)[0] == 409, 'batch containing claimed child fails')
    first = call(f'/orders/{ids[0]}', token=citizen)[1]
    check(first['order']['status'] == 'WAITING' and len(first['events']) == 2 and len(call('/messages', token=citizen)[1]) == notices_before, 'failed batch rolls back ownership events and notifications')
    check(call('/hall/claim', 'POST', {'ids': [ids[0]]}, volunteer)[0] == 200, 'remaining child can be claimed separately')
    act(ids[0], 'START', volunteer)
    act(ids[0], 'COMPLETE', volunteer, note='独立完成猫的救助')
    check(call(f'/orders/{ids[1]}', token=citizen)[1]['order']['status'] == 'ACCEPTED', 'completing one child does not complete sibling')
    check(call(f'/orders/{ids[1]}', token=volunteer)[0] == 403, 'group does not grant sibling access to other volunteer')
    new = call('/reports', 'POST', body, citizen)[1]['orders']
    batch = [x['id'] for x in new]
    for oid in batch: act(oid, 'APPROVE')
    with ThreadPoolExecutor(max_workers=2) as pool:
        results = list(pool.map(lambda t: call('/hall/claim', 'POST', {'ids': list(reversed(batch))}, t), [volunteer, second]))
    check(sorted(x[0] for x in results) == [200, 409], 'concurrent batch claims have exactly one winner')
    details = [call(f'/orders/{oid}', token=citizen)[1] for oid in batch]
    check(len({x['order']['volunteerId'] for x in details}) == 1 and all(x['order']['status'] == 'ACCEPTED' and len(x['events']) == 3 for x in details), 'batch ownership and claim events are consistent')
    check(not set(batch) & {x['id'] for x in call('/hall', token=volunteer)[1]}, 'claimed children removed from hall')
    # Manual assignment and self-claim must use the same state/version lock.
    race = call('/reports', 'POST', dict(body, animals=[body['animals'][0]]), citizen)[1]['orders'][0]['id']
    act(race, 'APPROVE')
    with ThreadPoolExecutor(max_workers=2) as pool:
        manual = pool.submit(act, race, 'ASSIGN', admin, volunteerId=me['id'])
        claim = pool.submit(call, '/hall/claim', 'POST', {'ids': [race]}, second)
        responses = [manual.result(), claim.result()]
    check(sum(x[0] == 200 for x in responses) == 1, 'manual assignment and self-claim cannot both win')
