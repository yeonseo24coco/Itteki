import type { ReactNode } from 'react';
import { Link } from 'react-router';
import { BellIcon, ChevronRight, CommunityIcon, DocIcon, PhraseIcon, SparkleIcon, TimelineIcon, UserIcon } from '../Icons';
import Mei, { type MeiMood } from '../Mei';

export const MENU: { to: string; icon: ReactNode; hint: string; title: string }[] = [
  { to: '/timeline', icon: <TimelineIcon />, hint: '단계별로 한눈에', title: '내 준비 타임라인' },
  { to: '/timeline', icon: <DocIcon />, hint: '발급일·유효기간까지', title: '서류 체크리스트' },
  { to: '/phrases', icon: <PhraseIcon />, hint: '은행·구청에서 바로 쓰는', title: '상황별 일본어 표현' },
  { to: '/ai', icon: <SparkleIcon />, hint: '질문·첨삭·일본어 만들기', title: 'AI 도우미 메이에게 묻기' },
  { to: '/community', icon: <CommunityIcon />, hint: '먼저 다녀온 선배들의 경험담', title: '커뮤니티에서 묻고 나누기' },
  { to: '/notifications', icon: <BellIcon />, hint: '마감 7일 전부터', title: '마감 알림 모아 보기' },
  { to: '/profile', icon: <UserIcon />, hint: '거주지·병역에 맞춰', title: '나에게 맞는 서류 설정' },
];

/** 로그인 홈의 컴팩트한 바로가기 (모바일 2열, PC 4열 아이콘 그리드) */
export function ShortcutGrid() {
  return (
    <section className="card hm-card hm-shortcuts" aria-labelledby="hm-shortcuts-title">
      <h2 id="hm-shortcuts-title" className="section-title">
        VisaMate 알차게 이용하기
      </h2>
      <ul className="hm-shortcut-grid">
        {MENU.map((m) => (
          <li key={m.title}>
            <Link to={m.to} className="hm-shortcut">
              <span className="menu-icon">{m.icon}</span>
              <span className="hm-shortcut-text">
                <small>{m.hint}</small>
                <strong>{m.title}</strong>
              </span>
            </Link>
          </li>
        ))}
      </ul>
    </section>
  );
}

/** 로그아웃 홈의 기존 메뉴 리스트 (그대로 유지) */
export function MenuList() {
  return (
    <section className="card menu-card" aria-labelledby="menu-title">
      <h2 id="menu-title" className="section-title">
        VisaMate 알차게 이용하기
      </h2>
      <ul className="menu-list">
        {MENU.map((m) => (
          <li key={m.title}>
            <Link to={m.to} className="menu-item">
              <span className="menu-icon">{m.icon}</span>
              <span className="menu-text">
                <small>{m.hint}</small>
                <strong>{m.title}</strong>
              </span>
              <span className="chev">
                <ChevronRight />
              </span>
            </Link>
          </li>
        ))}
      </ul>
    </section>
  );
}

const FEATURES: { mood: MeiMood; eyebrow: string; title: string; desc: string }[] = [
  {
    mood: 'happy',
    eyebrow: '타임라인',
    title: '할 일을 순서대로',
    desc: '비자 종류만 고르면 신청부터 정착까지 할 일과 마감일을 단계별로 정리해요.',
  },
  {
    mood: 'worried',
    eyebrow: '서류 체크',
    title: '빠뜨린 서류 없이',
    desc: '발급일과 유효기간까지 챙기고, 마감 7일 전부터 알림으로 알려 드려요.',
  },
  {
    mood: 'cheer',
    eyebrow: 'AI 도우미',
    title: '메이에게 바로 질문',
    desc: '궁금한 점을 묻고, 이유서 첨삭과 상황별 일본어 문장도 만들어요.',
  },
  {
    mood: 'sleepy',
    eyebrow: '커뮤니티',
    title: '선배들의 경험담',
    desc: '먼저 다녀온 사람들의 후기와 꿀팁을 보고, 막히는 건 물어보세요.',
  },
];

/** 로그아웃 홈 아래 기능 소개 카드 */
export function GuestFeatures() {
  return (
    <section className="hm-features" aria-labelledby="hm-features-title">
      <div className="hm-features-head">
        <p className="eyebrow">VisaMate로 할 수 있는 일</p>
        <h2 id="hm-features-title" className="headline sm">
          복잡한 준비, <em>네 가지</em>로 끝내요
        </h2>
      </div>
      <ul className="hm-feature-grid">
        {FEATURES.map((f) => (
          <li key={f.eyebrow} className="card hm-feature">
            <Mei size={64} mood={f.mood} />
            <div>
              <p className="eyebrow">{f.eyebrow}</p>
              <h3 className="hm-feature-title">{f.title}</h3>
              <p className="hm-feature-desc">{f.desc}</p>
            </div>
          </li>
        ))}
      </ul>
    </section>
  );
}
