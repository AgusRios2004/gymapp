import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import { Sidebar } from './SIdebar';
import { useAuth } from '../../context/AuthContext';
import type { User } from '../../types';

vi.mock('../../context/AuthContext', () => ({ useAuth: vi.fn() }));

function renderSidebarAs(role: User['role']) {
  vi.mocked(useAuth).mockReturnValue({
    user: { id: 5, name: 'Test', lastName: 'User', email: 't@t.com', role, token: 'tok' },
    login: vi.fn(),
    logout: vi.fn(),
    isAuthenticated: true,
  });
  render(
    <MemoryRouter>
      <Sidebar />
    </MemoryRouter>,
  );
}

// Spec 0006: la gestión de espacios es solo del ADMIN, igual que "Personal".
describe('Sidebar - ítem Espacios (spec 0006)', () => {
  it('AC-0006-17: aparece con un usuario ADMIN y apunta a /spaces', () => {
    renderSidebarAs('ADMIN');

    expect(screen.getByRole('link', { name: /Espacios/ })).toHaveAttribute('href', '/spaces');
  });

  it('AC-0006-17: no aparece con un PROFESSOR', () => {
    renderSidebarAs('PROFESSOR');

    expect(screen.queryByRole('link', { name: /Espacios/ })).not.toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Clases/ })).toBeInTheDocument();
  });
});
