import { describe, expect, it, vi } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { Badge } from '@/components/ui/Badge';
import { escapeCsvCell, formatMoney } from '@/lib/utils';
import { LoginPage } from '@/pages/LoginPage';

describe('EIS v2.0 Frontend Utilities & Components', () => {
  it('formats Ethiopian Birr currency amounts accurately', () => {
    expect(formatMoney(12500.5, 'ETB')).toBe('ETB 12,500.50');
    expect(formatMoney(0)).toBe('ETB 0.00');
  });

  it('escapes RFC 4180 CSV cells containing commas and quotes', () => {
    expect(escapeCsvCell('Addis, "ET"')).toBe('"Addis, ""ET"""');
    expect(escapeCsvCell('Plain')).toBe('Plain');
  });

  it('renders status Badges with expected semantic styling', () => {
    render(<Badge status="APPROVED" />);
    const el = screen.getByText('APPROVED');
    expect(el.className).toContain('emerald');
  });

  it('renders LoginPage and opens Create Account approval modal', () => {
    render(<LoginPage onSuccess={vi.fn()} />);
    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('Employee Information System');
    expect(screen.getByRole('button', { name: /Sign In/i })).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Create Account/i }));
    expect(screen.getByText('Create Account Request')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Submit for Approval/i })).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /Close modal/i }));

    fireEvent.click(screen.getByRole('button', { name: /Forgot password\?/i }));
    expect(screen.getByText('Forgot Password Recovery')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Request Reset Code/i })).toBeInTheDocument();
  });
});
