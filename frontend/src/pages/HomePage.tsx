import { Link } from 'react-router';
import { fetchHomeSummary } from '../api/home';
import { useAuth } from '../auth/AuthContext';
import { ExchangeRateCard, NewsCard, PhraseOfDayCard, PopularPostsCard } from '../components/home/InfoSections';
import { GuestFeatures, MenuList, ShortcutGrid } from '../components/home/MenuSections';
import { HomeHero, WeekTasksCard } from '../components/home/SummarySections';
import { useSection } from '../components/home/useSection';
import { ChevronRight } from '../components/Icons';
import Mei from '../components/Mei';
import '../styles/home.css';

/** 로그인 사용자 홈: 섹션마다 따로 불러오고 따로 실패한다 */
function MemberHome({ nickname }: { nickname: string }) {
  const summary = useSection(fetchHomeSummary);

  return (
    <div className="home hm">
      <HomeHero nickname={nickname} summary={summary.state} />
      <div className="hm-grid">
        <div className="hm-area-tasks">
          <WeekTasksCard summary={summary.state} onRetry={summary.reload} />
        </div>
        <div className="hm-area-phrase">
          <PhraseOfDayCard />
        </div>
        <div className="hm-area-rate">
          <ExchangeRateCard />
        </div>
        <div className="hm-area-news">
          <NewsCard />
        </div>
        <div className="hm-area-popular">
          <PopularPostsCard />
        </div>
        <div className="hm-area-menu">
          <ShortcutGrid />
        </div>
      </div>
    </div>
  );
}

/** 로그아웃(또는 사용자 확인 중) 홈: 기존 화면 + 기능 소개. home API는 부르지 않는다 */
function GuestHome({ checking }: { checking: boolean }) {
  return (
    <div className="home">
      <section className="page-hero">
        <h1 className="headline">
          <em>일본 비자</em> 준비,
          <br />
          메이랑 같이 해요
        </h1>
      </section>

      <div className="home-grid">
        <div className="guest-left">
          <section className="card hero-card" aria-label="VisaMate 소개">
            <p className="eyebrow">신청부터 일본 정착까지</p>
            <h2 className="card-title">할 일·서류·마감일을 메이가 정리해 드려요</h2>
            <div className="hero-art">
              <Mei size={150} sparkles />
            </div>
            <div className="cta-stack">
              <span className="bubble">3분이면 끝!</span>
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
          <section className="card guest-extra guest-steps" aria-label="이렇게 시작해요">
            <h2 className="guest-extra-title">이렇게 시작해요</h2>
            <ol className="guest-step-list">
              <li><span className="guest-step-no">1</span><span>가입하고</span></li>
              <li><span className="guest-step-no">2</span><span>내 비자를 등록하면</span></li>
              <li><span className="guest-step-no">3</span><span>할 일이 자동으로 만들어져요</span></li>
            </ol>
          </section>
          <section className="card guest-extra guest-trust" aria-label="기한 표시 안내">
            <h2 className="guest-extra-title">공식 기한과 권장 일정을 구분해요</h2>
            <p className="guest-extra-text">
              <span className="rule-badge official">공식 기한</span> 공식 안내에 근거한 기한이에요.{' '}
              <span className="rule-badge recommended">권장 일정</span> 준비를 돕는 일정이고, 출처 링크로 최신 내용을 확인할 수 있어요.
            </p>
          </section>
        </div>

        <MenuList />
      </div>

      {!checking && <GuestFeatures />}
    </div>
  );
}

export default function HomePage() {
  const { user } = useAuth();
  // user: undefined = 확인 중, null = 로그아웃
  if (user) return <MemberHome nickname={user.nickname} />;
  return <GuestHome checking={user === undefined} />;
}
