import { useCallback, useEffect, useRef, useState } from 'react';

const supported = typeof window !== 'undefined' && 'speechSynthesis' in window && 'SpeechSynthesisUtterance' in window;

/** 설치된 음성 중 일본어 음성 (ja-JP 우선) */
function pickJapaneseVoice(): SpeechSynthesisVoice | null {
  const voices = window.speechSynthesis.getVoices();
  return (
    voices.find((v) => v.lang === 'ja-JP') ??
    voices.find((v) => v.lang.toLowerCase().replace('_', '-').startsWith('ja')) ??
    null
  );
}

/**
 * Web Speech API로 일본어 문장을 읽어 준다.
 * 지원하지 않는 브라우저에서는 supported=false — 듣기 버튼을 숨긴다.
 */
export function useJapaneseSpeech() {
  const [speakingId, setSpeakingId] = useState<number | null>(null);
  const voiceRef = useRef<SpeechSynthesisVoice | null>(null);

  useEffect(() => {
    if (!supported) return;
    const synth = window.speechSynthesis;
    const update = () => {
      voiceRef.current = pickJapaneseVoice();
    };
    update();
    // 크롬은 음성 목록을 비동기로 채운다
    synth.addEventListener('voiceschanged', update);
    return () => {
      synth.removeEventListener('voiceschanged', update);
      synth.cancel(); // 화면을 떠나면 읽기 중단
    };
  }, []);

  const stop = useCallback(() => {
    if (!supported) return;
    window.speechSynthesis.cancel();
    setSpeakingId(null);
  }, []);

  const speak = useCallback((id: number, text: string) => {
    if (!supported) return;
    const synth = window.speechSynthesis;
    synth.cancel();
    const utter = new SpeechSynthesisUtterance(text);
    utter.lang = 'ja-JP';
    if (voiceRef.current) utter.voice = voiceRef.current;
    utter.rate = 0.9; // 학습용으로 조금 천천히
    const done = () => setSpeakingId((cur) => (cur === id ? null : cur));
    utter.onend = done;
    utter.onerror = done;
    setSpeakingId(id);
    synth.speak(utter);
  }, []);

  return { supported, speakingId, speak, stop };
}
