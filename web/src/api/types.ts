/**
 * Shapes of the API responses used by the web app. Scan endpoints mirror the Spring DTOs in
 * api/scan/dto; the others follow the design report (7.2, 8.3, 8.5) until their modules land.
 */

export type ScanStatus =
  | 'PROCESSING'
  | 'REJECTED_QUALITY'
  | 'MATCHED'
  | 'AMBIGUOUS'
  | 'NOT_FOUND'
  | 'CONFIRMED'
  | 'ERROR';

export type QualityIssue = 'LOW_RESOLUTION' | 'BLURRY' | 'TOO_DARK' | 'TOO_BRIGHT';

export interface ScanCreated {
  scanId: string;
  status: ScanStatus;
}

export interface Scan {
  scanId: string;
  status: ScanStatus;
  topScore: number | null;
  qualityIssues: QualityIssue[];
}
