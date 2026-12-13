export function Spinner({ label }: { label?: string }) {
  return (
    <div className="spinner-box" role="status">
      <span className="spinner" aria-hidden="true" />
      {label && <p>{label}</p>}
    </div>
  );
}
