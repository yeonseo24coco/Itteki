import { useCallback, useEffect, useState } from 'react';
import {
  createOffice,
  fetchAdminCountries,
  fetchAdminOffices,
  updateOffice,
  type AdminCountry,
  type AdminOffice,
  type OfficeInput,
} from '../../api/admin';
import { fetchProfileOptions, type Option } from '../../api/profile';
import { Field, FormDialog, adminErrorMessage, isBlank, isValidUrl, useNotice } from '../../components/admin/AdminUi';
import { PlusIcon } from '../../components/Icons';

function OfficeDialog({
  office,
  countries,
  regions,
  onClose,
  onSaved,
}: {
  office?: AdminOffice;
  countries: AdminCountry[];
  regions: Option[];
  onClose: () => void;
  onSaved: () => void;
}) {
  const [countryId, setCountryId] = useState(office ? String(office.countryId) : countries[0] ? String(countries[0].id) : '');
  const [name, setName] = useState(office?.name ?? '');
  const [address, setAddress] = useState(office?.address ?? '');
  const [phone, setPhone] = useState(office?.phone ?? '');
  const [website, setWebsite] = useState(office?.websiteUrl ?? '');
  const [codes, setCodes] = useState<string[]>(office?.jurisdictions.map((j) => j.code) ?? []);

  const initialCodes = office?.jurisdictions.map((j) => j.code).sort().join(',') ?? '';
  const dirty = office
    ? countryId !== String(office.countryId) ||
      name !== office.name ||
      address !== (office.address ?? '') ||
      phone !== (office.phone ?? '') ||
      website !== (office.websiteUrl ?? '') ||
      [...codes].sort().join(',') !== initialCodes
    : !isBlank(name) || !isBlank(address) || !isBlank(phone) || !isBlank(website) || codes.length > 0;
  const urlBad = !isBlank(website) && !isValidUrl(website);
  const invalid = !countryId || isBlank(name) || urlBad;

  const toggle = (code: string) => setCodes((cur) => (cur.includes(code) ? cur.filter((c) => c !== code) : [...cur, code]));

  return (
    <FormDialog
      title={office ? '공관 수정' : '공관 추가'}
      wide
      onClose={onClose}
      dirty={dirty}
      invalid={invalid}
      conflictMessage="같은 이름의 공관이 이미 있어요."
      onSubmit={async () => {
        const input: OfficeInput = {
          countryId: Number(countryId),
          name: name.trim(),
          ...(address.trim() ? { address: address.trim() } : {}),
          ...(phone.trim() ? { phone: phone.trim() } : {}),
          ...(website.trim() ? { websiteUrl: website.trim() } : {}),
          jurisdictions: codes,
        };
        if (office) await updateOffice(office.id, input);
        else await createOffice(input);
        onSaved();
      }}
    >
      <div className="admin-grid-2">
        <Field label="국가 *">
          <select value={countryId} required onChange={(e) => setCountryId(e.target.value)}>
            {countries.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name}
              </option>
            ))}
          </select>
        </Field>
        <Field label="공관 이름 *">
          <input value={name} required maxLength={100} onChange={(e) => setName(e.target.value)} />
        </Field>
      </div>
      <Field label="주소">
        <input value={address} maxLength={300} onChange={(e) => setAddress(e.target.value)} />
      </Field>
      <div className="admin-grid-2">
        <Field label="전화번호">
          <input type="tel" value={phone} maxLength={50} onChange={(e) => setPhone(e.target.value)} />
        </Field>
        <Field label="웹사이트">
          <input type="url" value={website} placeholder="https://" onChange={(e) => setWebsite(e.target.value)} />
          {urlBad && <small className="admin-field-error">http:// 또는 https://로 시작하는 주소를 입력해 주세요.</small>}
        </Field>
      </div>
      <fieldset className="admin-fieldset">
        <legend>
          관할 지역 <span className="admin-muted">{codes.length}곳 선택</span>
        </legend>
        {regions.length === 0 ? (
          <p className="admin-muted">지역 목록을 불러오는 중…</p>
        ) : (
          <div className="admin-checks">
            {regions.map((r) => (
              <label key={r.code} className="admin-check">
                <input type="checkbox" checked={codes.includes(r.code)} onChange={() => toggle(r.code)} />
                <span>{r.label}</span>
              </label>
            ))}
          </div>
        )}
      </fieldset>
    </FormDialog>
  );
}

export default function AdminOfficesPage() {
  const { setNotice, noticeView } = useNotice();
  const [offices, setOffices] = useState<AdminOffice[] | null>(null);
  const [countries, setCountries] = useState<AdminCountry[]>([]);
  const [regions, setRegions] = useState<Option[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [dialog, setDialog] = useState<{ office?: AdminOffice } | null>(null);

  const load = useCallback(async () => {
    setError(null);
    try {
      setOffices(await fetchAdminOffices());
    } catch (err) {
      setOffices((p) => p ?? []);
      setError(adminErrorMessage(err, '공관 목록을 불러오지 못했어요.'));
    }
  }, []);

  useEffect(() => {
    void load();
    fetchAdminCountries().then(setCountries).catch(() => undefined);
    fetchProfileOptions().then((o) => setRegions(o.regions)).catch(() => undefined);
  }, [load]);

  const countryName = (id: number) => countries.find((c) => c.id === id)?.name ?? '';

  return (
    <div className="admin-page-wrap">
      <div className="admin-page-head">
        <div>
          <h1 className="admin-page-title">공관</h1>
          <p className="admin-muted">사용자의 거주지에 맞는 관할 공관 안내에 쓰여요.</p>
        </div>
        <button type="button" className="btn btn-sm" disabled={countries.length === 0} onClick={() => setDialog({})}>
          <PlusIcon size={18} />
          <span>공관 추가</span>
        </button>
      </div>

      {noticeView}
      {error && (
        <p className="error" role="alert">
          {error}
        </p>
      )}

      <div className="admin-panel flush">
        <div className="admin-table-scroll">
          <table className="admin-table">
            <thead>
              <tr>
                <th scope="col">공관</th>
                <th scope="col">국가</th>
                <th scope="col">연락처</th>
                <th scope="col">관할 지역</th>
                <th scope="col">
                  <span className="sr-only">작업</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {offices === null ? (
                <tr>
                  <td colSpan={5} className="admin-empty-cell">
                    불러오는 중…
                  </td>
                </tr>
              ) : offices.length === 0 ? (
                <tr>
                  <td colSpan={5} className="admin-empty-cell">
                    등록된 공관이 없어요.
                  </td>
                </tr>
              ) : (
                offices.map((o) => (
                  <tr key={o.id}>
                    <th scope="row">
                      {o.name}
                      {o.address && <small className="admin-cell-sub">{o.address}</small>}
                    </th>
                    <td>{countryName(o.countryId)}</td>
                    <td>
                      {o.phone ?? '-'}
                      {o.websiteUrl && (
                        <small className="admin-cell-sub">
                          <a href={o.websiteUrl} target="_blank" rel="noreferrer noopener">
                            웹사이트
                          </a>
                        </small>
                      )}
                    </td>
                    <td>
                      <span className="admin-tags">
                        {o.jurisdictions.length === 0 ? <span className="admin-muted">-</span> : o.jurisdictions.map((j) => (
                          <span key={j.code} className="tag">
                            {j.label}
                          </span>
                        ))}
                      </span>
                    </td>
                    <td className="nowrap actions">
                      <button type="button" className="text-btn" onClick={() => setDialog({ office: o })}>
                        수정
                      </button>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      {dialog && (
        <OfficeDialog
          office={dialog.office}
          countries={countries}
          regions={regions}
          onClose={() => setDialog(null)}
          onSaved={() => {
            setNotice('저장했어요.');
            void load();
          }}
        />
      )}
    </div>
  );
}
