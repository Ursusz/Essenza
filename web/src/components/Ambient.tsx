/** Slow-drifting colour fields behind the glass, one per note family (iris, rose, amber, bergamot). */
export function Ambient() {
  return (
    <div className="ambient" aria-hidden="true">
      <span className="sillage iris" />
      <span className="sillage rose" />
      <span className="sillage amber" />
      <span className="sillage bergamot" />
    </div>
  );
}
