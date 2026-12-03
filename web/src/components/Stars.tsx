interface Props {
  value: number | null;
  /** Editable stars, for the review form. */
  onChange?: (value: number) => void;
  size?: 'small' | 'large';
}

export function Stars({ value, onChange, size = 'small' }: Props) {
  const rounded = Math.round(value ?? 0);
  if (onChange) {
    return (
      <div className={`stars ${size} editable`} role="radiogroup" aria-label="Evaluare">
        {[1, 2, 3, 4, 5].map((n) => (
          <button
            key={n}
            type="button"
            role="radio"
            aria-checked={n === rounded}
            aria-label={`${n} ${n === 1 ? 'stea' : 'stele'}`}
            onClick={() => onChange(n)}
          >
            {n <= rounded ? '★' : '☆'}
          </button>
        ))}
      </div>
    );
  }
  return (
    <span className={`stars ${size}`} aria-label={value == null ? 'fără evaluări' : `${rounded} din 5 stele`}>
      {'★★★★★'.slice(0, rounded)}
      {'☆☆☆☆☆'.slice(0, 5 - rounded)}
    </span>
  );
}
