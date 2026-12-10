import type { CSSProperties } from 'react';

export type MeiMood = 'happy' | 'cheer' | 'worried' | 'sleepy' | 'sad';

interface Props {
  mood?: MeiMood;
  /** 가로 폭(px). 세로는 같은 비율 */
  size?: number;
  /** 주변 반짝이·점 장식 (cheer는 항상 켜짐) */
  sparkles?: boolean;
  /** 스크린리더용 설명. 없으면 장식 이미지로 숨긴다 */
  label?: string;
  className?: string;
}

const LINE = '#3B4C74';
const INK = '#1D2A44';
const BLUSH = '#FFB8CB';
const SOFT = '#E4E9F2';

function Star({ x, y, r, color = LINE }: { x: number; y: number; r: number; color?: string }) {
  // 네 갈래 반짝이
  const d = `M${x} ${y - r} Q${x + r * 0.18} ${y - r * 0.18} ${x + r} ${y} Q${x + r * 0.18} ${y + r * 0.18} ${x} ${y + r} Q${x - r * 0.18} ${y + r * 0.18} ${x - r} ${y} Q${x - r * 0.18} ${y - r * 0.18} ${x} ${y - r}Z`;
  return <path d={d} fill={color} />;
}

/**
 * Itteki 마스코트 메이 — 남색 외곽선의 말랑한 찹쌀떡 친구.
 * 외부 이미지 없이 인라인 SVG로 그린다.
 */
export default function Mei({ mood = 'happy', size = 120, sparkles = false, label, className }: Props) {
  const showSparkles = sparkles || mood === 'cheer';
  const a11y = label ? { role: 'img', 'aria-label': label } : { 'aria-hidden': true };

  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 120 120"
      // PC(≥768px)에서는 --mei-scale(index.css)로 살짝 줄인다. 모바일은 1.
      style={{ '--mei-size': `${size}px` } as CSSProperties}
      className={`mei ${className ?? ''}`}
      {...a11y}
    >
      {showSparkles && (
        <g>
          <Star x={14} y={30} r={6} />
          <Star x={104} y={22} r={4.5} color="#FFC800" />
          <Star x={108} y={64} r={3.5} />
          <circle cx={22} cy={52} r={2} fill="#B9C6DA" />
          <circle cx={96} cy={40} r={2.2} fill="#B9C6DA" />
          <circle cx={8} cy={70} r={1.6} fill="#FFC800" />
        </g>
      )}

      {/* 바닥 그림자 */}
      <ellipse cx={60} cy={107} rx={33} ry={5.5} fill={SOFT} />

      {/* 두 팔 올림 (몸 뒤에 그려 어깨가 자연스럽게 묻히도록) */}
      {mood === 'cheer' && (
        <g stroke={LINE} strokeWidth={3} strokeLinecap="round" fill="#fff">
          <path d="M28 72 Q16 62 15 48" fill="none" />
          <circle cx={15} cy={45} r={4.5} />
          <path d="M92 72 Q104 62 105 48" fill="none" />
          <circle cx={105} cy={45} r={4.5} />
        </g>
      )}

      {/* 몸 */}
      <path
        d="M19 80 C19 48 37 30 60 30 C83 30 101 48 101 80 C101 96 85 103 60 103 C35 103 19 96 19 80 Z"
        fill="#fff"
        stroke={LINE}
        strokeWidth={3}
        strokeLinejoin="round"
      />
      {/* 머리 위 곱슬 한 가닥 */}
      <path
        d="M60 31 C56 22 62 15 67 18 C71 21 67 26 63 23"
        fill="none"
        stroke={LINE}
        strokeWidth={3}
        strokeLinecap="round"
      />
      {/* 몸통 하이라이트 */}
      <path d="M34 54 Q38 44 46 40" fill="none" stroke={SOFT} strokeWidth={4} strokeLinecap="round" />

      {/* 볼터치 */}
      <ellipse cx={39} cy={80} rx={6.5} ry={3.8} fill={BLUSH} />
      <ellipse cx={81} cy={80} rx={6.5} ry={3.8} fill={BLUSH} />

      {/* 눈 */}
      {mood === 'sleepy' ? (
        <g stroke={INK} strokeWidth={2.6} strokeLinecap="round" fill="none">
          <path d="M43 70 Q48 74 53 70" />
          <path d="M67 70 Q72 74 77 70" />
        </g>
      ) : mood === 'cheer' ? (
        <g stroke={INK} strokeWidth={2.8} strokeLinecap="round" fill="none">
          <path d="M43 71 Q48 64 53 71" />
          <path d="M67 71 Q72 64 77 71" />
        </g>
      ) : (
        <g fill={INK}>
          <circle cx={48} cy={69} r={4.2} />
          <circle cx={72} cy={69} r={4.2} />
          <circle cx={49.4} cy={67.6} r={1.3} fill="#fff" />
          <circle cx={73.4} cy={67.6} r={1.3} fill="#fff" />
        </g>
      )}

      {/* 눈썹 (걱정·시무룩) */}
      {(mood === 'worried' || mood === 'sad') && (
        <g stroke={INK} strokeWidth={2.4} strokeLinecap="round">
          <path d="M42 61 L52 57" />
          <path d="M78 61 L68 57" />
        </g>
      )}

      {/* 입 */}
      {mood === 'happy' && (
        <path d="M54 78 Q60 84 66 78" fill="none" stroke={INK} strokeWidth={2.6} strokeLinecap="round" />
      )}
      {mood === 'cheer' && <path d="M53 77 Q60 88 67 77 Z" fill={INK} stroke={INK} strokeWidth={2} strokeLinejoin="round" />}
      {mood === 'worried' && (
        <path
          d="M53 81 Q56.5 78 60 81 Q63.5 84 67 81"
          fill="none"
          stroke={INK}
          strokeWidth={2.4}
          strokeLinecap="round"
        />
      )}
      {mood === 'sleepy' && <ellipse cx={60} cy={81} rx={3} ry={2.4} fill={INK} />}

      {/* 시무룩: 처진 입과 눈물 */}
      {mood === 'sad' && (
        <g>
          <path d="M53 83 Q60 76 67 83" fill="none" stroke={INK} strokeWidth={2.6} strokeLinecap="round" />
          <path d="M43 75 C46 79 46 83 43 83 C40 83 40 79 43 75 Z" fill="#9CC2FF" />
        </g>
      )}

      {/* 땀방울 (걱정) */}
      {mood === 'worried' && <path d="M90 46 C95 53 95 58 90 58 C85 58 85 53 90 46 Z" fill="#9CC2FF" />}

      {/* z (졸림) */}
      {mood === 'sleepy' && (
        <g fill="none" stroke={LINE} strokeWidth={2.4} strokeLinecap="round" strokeLinejoin="round">
          <path d="M86 22 H95 L86 31 H95" />
          <path d="M101 10 H107 L101 16 H107" strokeWidth={2} />
        </g>
      )}
    </svg>
  );
}
