import { Link } from 'react-router';
import { ChevronRight } from '../components/Icons';
import Mei from '../components/Mei';

export default function NotFoundPage() {
  return (
    <section className="card empty-state">
      <Mei mood="worried" size={128} />
      <h1 className="card-title">페이지를 찾을 수 없어요</h1>
      <p className="card-sub">주소가 바뀌었거나 없는 페이지예요. 홈에서 다시 시작해 주세요.</p>
      <Link to="/" className="btn">
        <span>홈으로</span>
        <ChevronRight />
      </Link>
    </section>
  );
}
