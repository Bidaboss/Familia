// Cloud Monitoring requests (récit 1 sexies): the filters sent to Google stay valid.
import { describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { descriptorFilter, METRIC_PREFIXES, seriesFilter } from '../src/monitoring';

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

describe('timeSeries filter', () => {
  const bucket = 'demo.firebasestorage.app';

  test('the size of the photos counts only the photo bucket, and only the files really there', () => {
    assert.equal(
      seriesFilter('storage.googleapis.com/storage/v2/total_bytes', bucket),
      'metric.type = "storage.googleapis.com/storage/v2/total_bytes" AND resource.label.bucket_name = "demo.firebasestorage.app" AND metric.label.type = "live-object"',
    );
  });

  test('the downloads count only the photo bucket, never the code of the functions', () => {
    assert.equal(
      seriesFilter('storage.googleapis.com/network/sent_bytes_count', bucket),
      'metric.type = "storage.googleapis.com/network/sent_bytes_count" AND resource.label.bucket_name = "demo.firebasestorage.app"',
    );
  });

  test('the older size metric has no type label to test', () => {
    assert.ok(!seriesFilter('storage.googleapis.com/storage/total_bytes', bucket).includes('live-object'));
  });

  test('a Firestore metric is left as it was', () => {
    assert.equal(seriesFilter('firestore.googleapis.com/document/read_ops_count', bucket), 'metric.type = "firestore.googleapis.com/document/read_ops_count"');
  });
});
