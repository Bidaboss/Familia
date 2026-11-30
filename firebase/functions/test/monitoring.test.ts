// Cloud Monitoring requests (récit 1 sexies): the filters sent to Google stay valid.
import { describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { descriptorFilter, METRIC_PREFIXES } from '../src/monitoring';

describe('metricDescriptors filter', () => {
  test('one metric.type test per question, never joined by OR', () => {
    for (const prefix of METRIC_PREFIXES) {
      const filter = descriptorFilter(prefix);
      assert.equal(filter, `metric.type = starts_with("${prefix}")`);
      assert.ok(!/\sOR\s/.test(filter));
    }
  });

  test('asks about Firestore and Storage', () => {
    assert.deepEqual([...METRIC_PREFIXES], ['firestore.googleapis.com/', 'storage.googleapis.com/']);
  });
});
