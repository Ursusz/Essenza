import { useNavigate } from 'react-router-dom';
import { Icon } from './Icon';

interface Props {
  title: string;
  /** Where the back arrow goes; defaults to the previous page. */
  backTo?: string;
  dark?: boolean;
}

export function TopBar({ title, backTo, dark }: Props) {
  const navigate = useNavigate();
  const back = () => (backTo ? navigate(backTo) : window.history.length > 1 ? navigate(-1) : navigate('/'));
  return (
    <header className={dark ? 'top-bar dark' : 'top-bar'}>
      <button type="button" className="back" onClick={back} aria-label="Înapoi">
        <Icon name="chevronLeft" size={26} />
      </button>
      <h1>{title}</h1>
      <span className="back" aria-hidden="true" />
    </header>
  );
}
