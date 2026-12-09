import { BASE_DATE_LABELS, type BaseDates } from '../api/visas';

const HINTS: Record<keyof BaseDates, string> = {
  departureDate: '한국에서 출발하는 날',
  entryDate: '일본에 도착하는 날',
  moveInDate: '일본 거주지에 들어가는 날 (전입신고 기준)',
  residenceExpiryDate: '재류카드에 적힌 만료일 (갱신 기한 기준)',
};

interface Props {
  value: BaseDates;
  onChange: (next: BaseDates) => void;
}

/** 기준일 4종 입력. 모르는 날짜는 비워 두면 해당 할 일은 '기한 미정'이 된다. */
export default function BaseDatesFields({ value, onChange }: Props) {
  const keys = Object.keys(BASE_DATE_LABELS) as (keyof BaseDates)[];
  return (
    <div className="date-grid">
      {keys.map((key) => (
        <label key={key}>
          {BASE_DATE_LABELS[key]}
          <input
            type="date"
            value={value[key] ?? ''}
            onChange={(e) => onChange({ ...value, [key]: e.target.value || null })}
          />
          <small className="muted">{HINTS[key]}</small>
        </label>
      ))}
    </div>
  );
}
