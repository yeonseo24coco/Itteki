import { useEffect, useState } from 'react';
import {
  createVisaType,
  fetchAdminCountries,
  updateVisaType,
  type AdminCountry,
  type AdminVisaType,
  type VisaTypeInput,
} from '../../api/admin';
import { Field, FormDialog, isBlank } from './AdminUi';

/** 비자 종류 추가·수정 (code는 등록 후 수정 불가) */
export default function VisaTypeFormDialog({
  visaType,
  onClose,
  onSaved,
}: {
  visaType?: AdminVisaType;
  onClose: () => void;
  onSaved: (saved: AdminVisaType) => void;
}) {
  const [countries, setCountries] = useState<AdminCountry[]>([]);
  const [countryId, setCountryId] = useState(visaType ? String(visaType.countryId) : '');
  const [code, setCode] = useState(visaType?.code ?? '');
  const [name, setName] = useState(visaType?.name ?? '');
  const [description, setDescription] = useState(visaType?.description ?? '');
  const [sortOrder, setSortOrder] = useState(String(visaType?.sortOrder ?? 0));

  useEffect(() => {
    fetchAdminCountries()
      .then((list) => {
        setCountries(list);
        setCountryId((cur) => cur || (list[0] ? String(list[0].id) : ''));
      })
      .catch(() => undefined);
  }, []);

  const dirty = visaType
    ? name !== visaType.name || description !== (visaType.description ?? '') || sortOrder !== String(visaType.sortOrder) || countryId !== String(visaType.countryId)
    : !isBlank(code) || !isBlank(name) || !isBlank(description);
  const codeBad = !visaType && !/^[A-Za-z0-9_-]+$/.test(code.trim());
  const invalid = !countryId || codeBad || isBlank(name) || sortOrder === '' || !Number.isInteger(Number(sortOrder));

  async function submit() {
    const input: VisaTypeInput = {
      countryId: Number(countryId),
      code: code.trim(),
      name: name.trim(),
      ...(description.trim() ? { description: description.trim() } : {}),
      sortOrder: Number(sortOrder),
    };
    onSaved(visaType ? await updateVisaType(visaType.id, input) : await createVisaType(input));
  }

  return (
    <FormDialog
      title={visaType ? '비자 종류 수정' : '새 비자 종류'}
      onClose={onClose}
      onSubmit={submit}
      dirty={dirty}
      invalid={invalid}
      conflictMessage="같은 코드의 비자 종류가 이미 있어요."
    >
      <Field label="국가 *">
        <select value={countryId} required onChange={(e) => setCountryId(e.target.value)}>
          {countries.map((c) => (
            <option key={c.id} value={c.id}>
              {c.name}
            </option>
          ))}
        </select>
      </Field>
      <Field label="코드 *" hint={visaType ? '등록 후에는 바꿀 수 없어요.' : '영문 대문자·숫자·_ 권장 (예: WORKING_HOLIDAY)'}>
        <input value={code} required maxLength={50} disabled={Boolean(visaType)} onChange={(e) => setCode(e.target.value)} />
      </Field>
      <Field label="이름 *">
        <input value={name} required maxLength={100} onChange={(e) => setName(e.target.value)} />
      </Field>
      <Field label="설명">
        <textarea className="admin-textarea" rows={3} value={description} maxLength={500} onChange={(e) => setDescription(e.target.value)} />
      </Field>
      <Field label="정렬 순서 *" hint="작을수록 먼저 보여요">
        <input type="number" value={sortOrder} required onChange={(e) => setSortOrder(e.target.value)} />
      </Field>
    </FormDialog>
  );
}
