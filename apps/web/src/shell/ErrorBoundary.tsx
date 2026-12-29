import { Component, type ReactNode } from 'react'

/** Awaria jednego ekranu nie zabiera nawigacji. Najczęściej pomaga świeża wersja strony. */
export default class ErrorBoundary extends Component<{ children: ReactNode }, { failed: boolean }> {
  state = { failed: false }

  static getDerivedStateFromError() {
    return { failed: true }
  }

  render() {
    if (!this.state.failed) return this.props.children
    return (
      <div className="panel panel-danger" role="alert">
        <p>Ten ekran się zepsuł.</p>
        <button type="button" onClick={() => window.location.reload()}>
          Odśwież stronę
        </button>
      </div>
    )
  }
}
