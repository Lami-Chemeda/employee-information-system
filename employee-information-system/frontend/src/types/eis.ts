export type Role = 'STAFF' | 'MANAGER' | 'HR' | 'ADMIN';

export interface AuthSession {
  token: string;
  username: string;
  role: Role;
  employeeId: number | null;
  mustChangePassword: boolean;
}

export interface DashboardResponse {
  scopeLabel: string;
  totalEmployees: number;
  activeEmployees: number;
  onLeaveTodayCount: number;
  departmentsCount: number;
  pendingLeaveCount: number;
  checkedInTodayCount: number;
  monthlyPayrollTotal: number;
  expiringDocumentsCount: number;
  unreadNotificationsCount: number;
  currencySymbol: string;
  chartData: { name: string; value: number }[];
  alerts: { severity: string; title: string; detail: string }[];
}

export interface EmployeeView {
  id: number;
  employeeCode: string;
  firstName: string;
  lastName: string;
  fullName: string;
  city: string;
  address: string;
  phone: string;
  salary: number;
  dateOfBirth: string | null;
  age: number;
  sex: 'M' | 'F';
  contractType: 'FULL_TIME' | 'PART_TIME' | 'CONTRACT' | 'INTERN';
  emergencyContactName: string;
  emergencyContactPhone: string;
  photoPath: string;
  deleted: boolean;
  jobTitle: string;
  departmentId: number | null;
  departmentName: string;
  hireDate: string | null;
  probationEndDate: string | null;
  employmentStatus: 'ACTIVE' | 'INACTIVE' | 'ON_LEAVE' | 'TERMINATED';
  email: string;
  managerId: number | null;
  managerName: string;
  bankAccount: string;
  tinNumber: string;
}

export interface OnboardingTask {
  id: number;
  employeeId: number;
  title: string;
  category: string;
  completed: boolean;
  dueDate: string | null;
  completedBy: string | null;
  completedAt: string | null;
}

export interface OrgChartNode {
  id: number;
  employeeCode: string;
  fullName: string;
  jobTitle: string;
  departmentName: string;
  managerId: number | null;
  employmentStatus: string;
}

export interface DepartmentView {
  id: number;
  code: string;
  name: string;
  description: string;
  location: string;
  budget: number;
  headEmployeeId: number | null;
  headEmployeeName: string;
  activeEmployees: number;
  monthlySalaryTotal: number;
  active: boolean;
}

export interface LeaveBalanceView {
  code: string;
  displayName: string;
  annualQuota: number;
  adjustments: number;
  usedDays: number;
  pendingDays: number;
  remainingDays: number;
}

export interface LeavePolicy {
  code: string;
  displayName: string;
  annualQuota: number;
  carryForwardMax: number;
  paid: boolean;
  requiresDocument: boolean;
  active: boolean;
}

export interface Holiday {
  holidayDate: string;
  name: string;
}

export interface WorkShift {
  id: number;
  name: string;
  startTime: string;
  endTime: string;
  graceMinutes: number;
  breakMinutes: number;
  standardMinutes: number;
  overnight: boolean;
}

export interface PayslipView {
  entryId: number;
  runId: number;
  year: number;
  month: number;
  runStatus: string;
  organizationName: string;
  currencySymbol: string;
  employeeId: number;
  employeeCode: string;
  employeeName: string;
  jobTitle: string;
  department: string;
  bankAccount: string;
  tinNumber: string;
  baseSalary: number;
  allowances: number;
  bonuses: number;
  overtimeHours: number;
  overtimePay: number;
  unpaidLeaveDays: number;
  unpaidLeaveDeduction: number;
  grossPay: number;
  taxDeduction: number;
  employeePension: number;
  employerPension: number;
  otherDeductions: number;
  netPay: number;
  notes: string;
}

export interface AccountRequestRow {
  id: number;
  username: string;
  employeeCode: string;
  fullName: string;
  email: string;
  phone: string;
  requestedRole: Role;
  status: string;
  employeeId: number | null;
  reviewedBy: string | null;
  decisionNote: string;
  reviewedAt: string | null;
  createdAt: string;
}

export interface PasswordResetRequestRow {
  id: number;
  username: string;
  contactInfo: string;
  reason: string;
  status: string;
  expiresAt: string | null;
  reviewedBy: string | null;
  reviewedAt: string | null;
  createdAt: string;
}

export interface HrUserRow {
  username: string;
  role: Role;
  employeeId: number | null;
  active: boolean;
  mustChangePassword: boolean;
}

export interface SystemSetting {
  settingKey: string;
  settingValue: string;
  description: string;
}

export interface TaxBracket {
  id: number;
  minIncome: number;
  maxIncome: number | null;
  ratePercent: number;
  deductionAmount: number;
  active: boolean;
}

export interface NotificationRow {
  id: number;
  username: string;
  category: string;
  title: string;
  message: string;
  targetView: string;
  read: boolean;
  createdAt: string;
}

export interface AnnouncementRow {
  id: number;
  title: string;
  body: string;
  audienceRole: string;
  publishDate: string;
  expiryDate: string | null;
  createdBy: string;
}

export interface AuditEventRow {
  id: number;
  actor: string;
  action: string;
  module: string;
  target: string;
  outcome: string;
  details: string;
  createdAt: string;
}

export type NavKey =
  | 'dashboard'
  | 'profile'
  | 'employees'
  | 'departments'
  | 'org-chart'
  | 'attendance'
  | 'leave'
  | 'payroll'
  | 'reviews-docs'
  | 'comms'
  | 'account-requests'
  | 'accounts'
  | 'audit'
  | 'settings';
