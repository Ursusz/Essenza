import { TopBar } from '../components/TopBar';

/** Screens planned for later sprints (authenticity check). */
export default function ComingSoonPage({ title, withBack = false }: { title: string; withBack?: boolean }) {
  return (
    <>
      {withBack ? <TopBar title={title} /> : <header className="page-header"><h1>{title}</h1></header>}
      <div className="empty-state">
        <p>Ecranul „{title}” va fi disponibil în curând.</p>
      </div>
    </>
  );
}
