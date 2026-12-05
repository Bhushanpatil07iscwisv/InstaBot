export type UserRole = 'USER' | 'ADMIN';

export type DayStatus = 'PENDING' | 'ACCEPTED' | 'UNVERIFIED' | 'REJECTED';

export type LedgerEntryType =
  | 'DAILY_REWARD'
  | 'REDEMPTION_RESERVE'
  | 'REDEMPTION_PAID'
  | 'REDEMPTION_REVERSED'
  | 'COMPENSATING_ADJUSTMENT';

export type LedgerStatus = 'PENDING' | 'AVAILABLE' | 'RESERVED' | 'PAID' | 'REVERSED';

export type SubscriptionStatus =
  | 'ACTIVE'
  | 'INTRODUCTORY'
  | 'GRACE_PERIOD'
  | 'EXPIRED'
  | 'CANCELLED'
  | 'REFUNDED';

export interface User {
  id: string;
  email: string;
  password_hash: string;
  role: UserRole;
  created_at: string;
}

export interface DailyTelemetry {
  id: string;
  user_id: string;
  reward_date: string;
  committed_limit: number;
  observed_count: number;
  goal_type: 'REELS_COUNT' | 'WHOLE_APP_TIME';
  override_used: boolean;
  monitoring_coverage_percent: number;
  status: DayStatus;
  rejection_reason?: string;
  synced_at: string;
}

export interface CoinLedgerEntry {
  id: string;
  user_id: string;
  reward_date: string;
  entry_type: LedgerEntryType;
  coins: number;
  paise: number;
  status: LedgerStatus;
  idempotency_key: string;
  notes: string;
  created_at: string;
}

export interface Subscription {
  id: string;
  user_id: string;
  store: 'GOOGLE_PLAY';
  purchase_token: string;
  subscription_id: string;
  status: SubscriptionStatus;
  intro_period: boolean;
  start_date: string;
  expires_at: string;
  renewal_date: string;
  created_at: string;
}

export interface PayoutRequest {
  id: string;
  user_id: string;
  coins: number;
  paise: number;
  status: 'PENDING' | 'RESERVED' | 'PROCESSING' | 'COMPLETED' | 'FAILED' | 'REVERSED';
  payment_method: 'UPI_SANDBOX';
  payout_address: string;
  idempotency_key: string;
  provider_reference?: string;
  failure_reason?: string;
  created_at: string;
}

export interface SponsorCampaign {
  id: string;
  sponsor_name: string;
  sponsor_type: 'COLLEGE' | 'EMPLOYER';
  budget_paise: number;
  allocated_paise: number;
  start_date: string;
  end_date: string;
  status: 'ACTIVE' | 'COMPLETED';
}
