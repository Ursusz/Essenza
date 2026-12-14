const GRADIENTS = [
  ['#ff9a8b', '#ff6a88'],
  ['#a18cd1', '#7f7fd5'],
  ['#5ee7df', '#3fa7d6'],
  ['#f6d365', '#fda085'],
  ['#84fab0', '#45c4a0'],
  ['#c471f5', '#fa71cd'],
];

/** Initials on a soft gradient picked from the name, like contact photos without a picture. */
export function Avatar({ name, size = 'medium' }: { name?: string | null; size?: 'small' | 'medium' | 'large' }) {
  const clean = (name ?? '').trim();
  const initials = clean
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part[0]!.toUpperCase())
    .join('');
  const hash = [...clean].reduce((sum, ch) => (sum * 31 + ch.charCodeAt(0)) >>> 0, 7);
  const [from, to] = GRADIENTS[hash % GRADIENTS.length];
  return (
    <span className={`avatar ${size}`} style={{ backgroundImage: `linear-gradient(135deg, ${from}, ${to})` }} aria-hidden="true">
      {initials || '•'}
    </span>
  );
}
