import type { ReactNode } from 'react';
import { Link } from 'react-router';
import { AiDisclaimer, LimitNotice, UsageChip, useAiUsage } from '../../components/AiParts';
import { ChevronRight, PenIcon, PhraseIcon, QuestionIcon } from '../../components/Icons';
import Mei from '../../components/Mei';

const MENU: { to: string; icon: ReactNode; hint: string; title: string }[] = [
  { to: '/ai/qna', icon: <QuestionIcon />, hint: '공식 안내를 바탕으로', title: '비자 Q&A' },
  { to: '/ai/writing', icon: <PenIcon />, hint: '잘한 점과 고칠 점을 콕콕', title: '이유서·계획서 첨삭' },
  { to: '/ai/phrase', icon: <PhraseIcon />, hint: '내 상황에 딱 맞는 한마디', title: '상황별 일본어 만들기' },
];

export default function AiHubPage() {
  const { usage, exhausted } = useAiUsage();

  return (
    <section className="ai-page">
      <div className="page-head ai-head">
        <div>
          <p className="eyebrow">AI 도우미</p>
          <h1 className="headline">
            궁금한 건
            <br />
            메이에게 <em>물어보세요</em>
          </h1>
          <div className="ai-head-meta">
            <UsageChip usage={usage} />
          </div>
        </div>
        <Mei mood={exhausted ? 'sleepy' : 'cheer'} size={96} className="page-head-mei" />
      </div>

      {exhausted && <LimitNotice />}

      <section className="card menu-card" aria-labelledby="ai-menu-title">
        <h2 id="ai-menu-title" className="section-title">
          메이가 도와줄 수 있는 일
        </h2>
        <ul className="menu-list">
          {MENU.map((m) => (
            <li key={m.to}>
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

      <AiDisclaimer />
    </section>
  );
}
