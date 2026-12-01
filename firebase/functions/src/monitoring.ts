// The real MonitoringReader of récit 1 sexies: the Cloud Monitoring REST API (v3), called with the
// token of the functions' service account. That account needs the « Lecteur Monitoring » role
// (roles/monitoring.viewer); without it, the calls fail and the day is kept with an error.

import { applicationDefault } from 'firebase-admin/app';
import { MonitoringReader } from './consumption';

const API = 'https://monitoring.googleapis.com/v3';

function projectId(): string {
  const fromConfig = process.env.FIREBASE_CONFIG ? (JSON.parse(process.env.FIREBASE_CONFIG).projectId as string | undefined) : undefined;
  const id = process.env.GCLOUD_PROJECT ?? process.env.GOOGLE_CLOUD_PROJECT ?? fromConfig;
  if (!id) throw new Error('No project id');
  return id;
}

async function get(path: string, params: Record<string, string>): Promise<Record<string, unknown>> {
  const token = (await applicationDefault().getAccessToken()).access_token;
  const url = `${API}/projects/${projectId()}/${path}?${new URLSearchParams(params)}`;
  const response = await fetch(url, { headers: { Authorization: `Bearer ${token}` } });
  if (!response.ok) {
    // What Google says goes to the card of the admin principal: a missing role, an API switched off
    // and a bad request are told apart there (retour d'essai, 21/11).
    const text = await response.text().catch(() => '');
    let message = text;
    try {
      message = (JSON.parse(text) as { error?: { message?: string } }).error?.message ?? text;
    } catch {
      // Not JSON: the text is kept as it is.
    }
    throw new Error(`Monitoring ${response.status} (${path}) : ${message}`.slice(0, 300));
  }
  return (await response.json()) as Record<string, unknown>;
}

export const METRIC_PREFIXES = ['firestore.googleapis.com/', 'storage.googleapis.com/'] as const;

/** The filter of one family of metrics: a single metric.type test, never joined by « OR ». */
export function descriptorFilter(prefix: string): string {
  return `metric.type = starts_with("${prefix}")`;
}

/**
 * The bucket of the photos: the default one of the project. The project has other buckets, kept by
 * Google for the code of the functions (gcf-v2-sources, gcf-v2-uploads); after each publication
 * their old copies stay 7 days as « soft deleted », about 1,4 Go: they are not photos (retour
 * d'essai du 01/12, « Photos gardées : 1,5 Go » for 4 Mo of photos).
 */
export function photoBucket(): string {
  const fromConfig = process.env.FIREBASE_CONFIG ? (JSON.parse(process.env.FIREBASE_CONFIG).storageBucket as string | undefined) : undefined;
  return fromConfig ?? `${projectId()}.firebasestorage.app`;
}

/**
 * The filter of the series of [metricType]. A Storage metric only counts the photo bucket, and its
 * size only the files really there (live-object): never the copies Google keeps after a delete.
 */
export function seriesFilter(metricType: string, bucket: string): string {
  if (!metricType.startsWith('storage.googleapis.com/')) return `metric.type = "${metricType}"`;
  const live = metricType.endsWith('/v2/total_bytes') ? ' AND metric.label.type = "live-object"' : '';
  return `metric.type = "${metricType}" AND resource.label.bucket_name = "${bucket}"${live}`;
}

interface Point {
  value?: { int64Value?: string; doubleValue?: number };
}

export const cloudMonitoring: MonitoringReader = {
  async metricTypes() {
    const types: string[] = [];
    // One question per prefix: Google refuses an « OR » between two metric.type tests (retour du 30/11,
    // « Monitoring 400 (metricDescriptors) : OR can only be used to connect a list of labels »).
    for (const prefix of METRIC_PREFIXES) {
      let pageToken = '';
      do {
        const page = await get('metricDescriptors', {
          filter: descriptorFilter(prefix),
          ...(pageToken ? { pageToken } : {}),
        });
        for (const d of (page.metricDescriptors as { type: string }[] | undefined) ?? []) types.push(d.type);
        pageToken = (page.nextPageToken as string | undefined) ?? '';
      } while (pageToken);
    }
    return types;
  },

  async total(metricType, start, end, gauge) {
    const seconds = Math.round((end.getTime() - start.getTime()) / 1000);
    const page = await get('timeSeries', {
      filter: seriesFilter(metricType, photoBucket()),
      'interval.startTime': start.toISOString(),
      'interval.endTime': end.toISOString(),
      'aggregation.alignmentPeriod': `${seconds}s`,
      'aggregation.perSeriesAligner': gauge ? 'ALIGN_MAX' : 'ALIGN_SUM',
      'aggregation.crossSeriesReducer': gauge ? 'REDUCE_MAX' : 'REDUCE_SUM',
    });
    const series = (page.timeSeries as { points?: Point[] }[] | undefined) ?? [];
    const values = series.flatMap((s) => s.points ?? []).map((p) => Number(p.value?.int64Value ?? p.value?.doubleValue ?? 0));
    if (values.length === 0) return null;
    return gauge ? Math.max(...values) : values.reduce((a, b) => a + b, 0);
  },
};
