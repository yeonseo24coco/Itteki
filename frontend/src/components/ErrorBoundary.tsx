import { Component, type ErrorInfo, type ReactNode } from 'react';
import ErrorScreen from './ErrorScreen';

interface Props {
  children: ReactNode;
  /** 값이 바뀌면(다른 화면으로 이동) 오류 상태를 푼다 */
  resetKey?: string;
  /** "홈으로"가 가는 주소 */
  homeHref?: string;
}

/** 렌더링 중 예외가 나도 흰 화면이 되지 않게 한다. 내부 정보는 콘솔에만 남긴다. */
export default class ErrorBoundary extends Component<Props, { failed: boolean }> {
  state = { failed: false };

  static getDerivedStateFromError() {
    return { failed: true };
  }

  componentDidCatch(error: unknown, info: ErrorInfo) {
    console.error('화면 렌더링 오류', error, info.componentStack);
  }

  componentDidUpdate(prev: Props) {
    if (this.state.failed && prev.resetKey !== this.props.resetKey) this.setState({ failed: false });
  }

  render() {
    if (!this.state.failed) return this.props.children;
    return <ErrorScreen homeHref={this.props.homeHref} onRetry={() => this.setState({ failed: false })} />;
  }
}
