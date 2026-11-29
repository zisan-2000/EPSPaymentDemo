import test from 'node:test';
import assert from 'node:assert/strict';

const origin = 'http://127.0.0.1:8765';
test('assetlinks is public JSON with the debug certificate', async () => {
  const response = await fetch(origin + '/.well-known/assetlinks.json', { redirect: 'manual' });
  assert.equal(response.status, 200);
  assert.equal(response.headers.get('content-type'), 'application/json');
  const [statement] = await response.json();
  assert.equal(statement.target.package_name, 'com.example.epspaymentdemo');
  assert.match(statement.target.sha256_cert_fingerprints[0], /^([A-F0-9]{2}:){31}[A-F0-9]{2}$/);
});
test('three static callbacks do not reflect query strings or declare success', async () => {
  for (const kind of ['success', 'fail', 'cancel']) {
    const response = await fetch(origin + '/eps/' + kind + '?state=PRIVATE_TEST_MARKER&Status=Success');
    assert.equal(response.status, 200);
    assert.equal(response.headers.get('referrer-policy'), 'no-referrer');
    const body = await response.text();
    assert.ok(!body.includes('PRIVATE_TEST_MARKER'));
    assert.ok(body.includes('does not confirm payment status'));
  }
});
test('project files and other paths are never served', async () => {
  for (const path of ['/local.properties', '/.git/config', '/', '/eps/success/extra']) {
    assert.equal((await fetch(origin + path)).status, 404);
  }
  assert.equal((await fetch(origin + '/eps/success', { method: 'POST' })).status, 405);
});
