import type { ReactNode } from 'react';
import { Link } from 'react-router';
import { fetchHomeSummary, type HomeSummary } from '../api/home';
import { useAuth } from '../auth/AuthContext';
import BoardingPass, { FujiBand, Route } from '../components/home/BoardingPass';
import { ExchangeRateCard, NewsCard, PhraseOfDayCard, PopularPostsCard } from '../components/home/InfoSections';
import { SectionError, Skeleton } from '../components/home/SectionParts';
import { useSection } from '../components/home/useSection';
import { ChevronRight } from '../components/Icons';
import '../styles/home.css';

function Hero({ title }: { title: ReactNode }) {
  return (
    <header className="bp-hero">
      <p className="bp-kicker">
        <span lang="ja">いってきます</span> · 다녀오겠습니다
      </p>
      <h1>{title}</h1>
      <FujiBand />
    </header>
  );
}

function memberTitle(nickname: string, data: HomeSummary | null): ReactNode {
  const days = data?.visa?.daysUntilDeparture ?? null;
  if (!data) return `${nickname}님, 반가워요`;
  if (days === null) return `${nickname}님, 일본 갈 준비를 해요`;
  if (days > 0) {
    return (
      <>
        <span className="bp-lead">{nickname}님, 일본까지</span>{' '}
        <span className="bp-days">
          <strong>{days}</strong>일
        </span>
      </>
    );
  }
  if (days === 0) return `${nickname}님, 오늘 일본으로 떠나요`;
  return `${nickname}님, 일본 생활 ${-days}일째예요`;
}

/** 로그인 사용자 홈: 섹션마다 따로 불러오고 따로 실패한다 */
function MemberHome({ nickname }: { nickname: string }) {
  const summary = useSection(fetchHomeSummary);
  const data = summary.state.status === 'ok' ? summary.state.data : null;

  return (
    <div className="home hm">
      <Hero title={memberTitle(nickname, data)} />
      {summary.state.status === 'loading' && (
        <section className="card">
          <Skeleton lines={5} label="탑승권" />
        </section>
      )}
      {summary.state.status === 'error' && (
        <section className="card">
          <SectionError what="준비 현황" onRetry={summary.reload} />
        </section>
      )}
      {data?.visa && <BoardingPass key={data.visa.id} visa={data.visa} />}
      {data && !data.visa && (
        <section className="card bp-empty">
          <h2 className="hm-title">첫 비자를 등록하면 탑승권이 만들어져요</h2>
          <p className="hm-note">날짜는 몰라도 괜찮아요. 비자 종류만 고르면 할 일과 서류가 정리돼요.</p>
          <Link to="/visas/new" className="btn">
            <span>비자 등록하기</span>
            <ChevronRight />
          </Link>
        </section>
      )}
      <div className="hm-three">
        <PhraseOfDayCard />
        <ExchangeRateCard />
        <NewsCard />
      </div>
      <PopularPostsCard />
      {/* 모바일 탭바에 없는 기능 */}
      <nav className="bp-quick" aria-label="더 보기">
        <Link to="/ai">AI 도우미</Link>
        <Link to="/visas/new">비자 등록</Link>
      </nav>
    </div>
  );
}

/** 로그아웃(또는 사용자 확인 중) 홈. home API는 부르지 않는다 */
function GuestHome({ checking }: { checking: boolean }) {
  return (
    <div className="home hm">
      <Hero title="일본 갈 준비, 한 장에 모아요" />
      <section className="card bp-ticket sample" aria-label="탑승권 예시">
        <div className="bp-main">
          <Route />
          <dl className="bp-facts">
            {['비자', '출국일', '현재 단계'].map((k) => (
              <div key={k}>
                <dt>{k}</dt>
                <dd>
                  <span aria-hidden="true">—</span>
                  <span className="sr-only">비어 있음</span>
                </dd>
              </div>
            ))}
          </dl>
        </div>
        <div className="bp-stub">
          <span className="bp-example">예시</span>
          <p>비자를 등록하면 나의 탑승권이 만들어져요.</p>
          {checking ? (
            <span className="btn btn-block is-loading" aria-hidden="true">
              <span>불러오는 중…</span>
            </span>
          ) : (
            <Link to="/signup" className="btn btn-block">
              <span>무료로 시작하기</span>
              <ChevronRight />
            </Link>
          )}
        </div>
      </section>
      <div className="hm-two">
        <section className="card hm-card" aria-labelledby="guest-steps">
          <h2 id="guest-steps" className="hm-title">
            이렇게 시작해요
          </h2>
          <ol className="bp-steps">
            <li>가입하고</li>
            <li>내 비자를 등록하면</li>
            <li>할 일이 자동으로 만들어져요</li>
          </ol>
        </section>
        <section className="card hm-card" aria-labelledby="guest-trust">
          <h2 id="guest-trust" className="hm-title">
            공식 기한과 권장 일정을 구분해요
          </h2>
          <p className="bp-trust">
            <span className="rule-badge official">공식 기한</span> 공식 안내에 근거한 기한이에요.
          </p>
          <p className="bp-trust">
            <span className="rule-badge recommended">권장 일정</span> 준비를 돕는 일정이에요.
          </p>
        </section>
      </div>
    </div>
  );
}

export default function HomePage() {
  const { user } = useAuth();
  // user: undefined = 확인 중, null = 로그아웃
  if (user) return <MemberHome nickname={user.nickname} />;
  return <GuestHome checking={user === undefined} />;
}
