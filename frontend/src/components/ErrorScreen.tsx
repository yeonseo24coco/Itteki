import Mei from './Mei';

export default function ErrorScreen({ onRetry, homeHref = '/' }: { onRetry: () => void; homeHref?: string }) {
  return (
    <section className="card empty-state" role="alert">
      <Mei mood="sad" size={128} />
      <h1 className="card-title">문제가 생겼어요</h1>
      <p className="card-sub">화면을 보여드리지 못했어요. 잠시 후 다시 시도해 주세요.</p>
      <div className="error-actions">
        <button type="button" className="btn" onClick={onRetry}>
          <span>다시 시도</span>
        </button>
        {/* 라우터 밖에서도 쓰고, 꼬인 상태를 비우도록 새로 불러온다 */}
        <a href={homeHref} className="btn btn-secondary">
          <span>홈으로</span>
        </a>
      </div>
    </section>
  );
}
