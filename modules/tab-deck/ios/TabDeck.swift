import ExactAppModules
import Foundation
import UIKit
import WebKit

final class TabDeckModule: ExactModule {
  override class var views: [String: ExactNativeFactory] {
    [TabDeckView.tag: TabDeckView.factory { _, events in TabDeckView(events: events) }]
  }
}

private struct SiteEntryPayload: Decodable {
  let id: String
  let name: String
  let url: String
}

private final class DeckEntry: NSObject, WKUIDelegate {
  let webView: WKWebView
  var loadedUrl: String = ""

  override init() {
    let config = WKWebViewConfiguration()
    config.websiteDataStore = .default()
    config.allowsInlineMediaPlayback = true
    config.defaultWebpagePreferences.allowsContentJavaScript = true
    self.webView = WKWebView(frame: .zero, configuration: config)
    super.init()
    webView.uiDelegate = self
    webView.allowsBackForwardNavigationGestures = true
    webView.autoresizingMask = [.flexibleWidth, .flexibleHeight]
    webView.backgroundColor = .white
    webView.isOpaque = true
  }

  func loadIfNeeded(_ urlString: String) {
    guard loadedUrl != urlString, let url = URL(string: urlString) else { return }
    loadedUrl = urlString
    webView.load(URLRequest(url: url))
  }

  func webView(
    _ webView: WKWebView,
    createWebViewWith configuration: WKWebViewConfiguration,
    for navigationAction: WKNavigationAction,
    windowFeatures: WKWindowFeatures
  ) -> WKWebView? {
    if navigationAction.targetFrame == nil, let url = navigationAction.request.url {
      webView.load(URLRequest(url: url))
    }
    return nil
  }

  func teardown() {
    webView.stopLoading()
    webView.uiDelegate = nil
    webView.navigationDelegate = nil
    webView.removeFromSuperview()
  }
}

private final class DeckContainer: UIView {
  override func layoutSubviews() {
    super.layoutSubviews()
    for sub in subviews {
      sub.frame = bounds
    }
  }
}

private final class TabDeckView: LocalTabDeck_TabDeck {
  private let container = DeckContainer()
  private var entries: [String: DeckEntry] = [:]
  private var lastNavSerial: String?
  private var currentActiveId: String = ""

  override var view: UIView { container }

  override init(events: ExactNativeEvents) {
    super.init(events: events)
    container.backgroundColor = .white
    container.clipsToBounds = true
  }

  override func update(_ props: Props) {
    let isCovered = props.covered == "1"
    container.isHidden = isCovered
    container.isUserInteractionEnabled = !isCovered

    let decoded = (try? JSONDecoder().decode(
      [SiteEntryPayload].self,
      from: Data(props.sitesJson.utf8)
    )) ?? []

    let validIds = Set(decoded.map(\.id))
    for (id, entry) in Array(entries) where !validIds.contains(id) {
      entry.teardown()
      entries.removeValue(forKey: id)
    }

    for item in decoded {
      let entry: DeckEntry
      if let existing = entries[item.id] {
        entry = existing
      } else {
        let created = DeckEntry()
        created.webView.frame = container.bounds
        container.addSubview(created.webView)
        entries[item.id] = created
        entry = created
      }
      entry.loadIfNeeded(item.url)
      let isActive = item.id == props.activeId
      entry.webView.isHidden = !isActive
      if isActive {
        container.bringSubviewToFront(entry.webView)
      }
    }

    currentActiveId = props.activeId

    if let previousSerial = lastNavSerial {
      if previousSerial != props.navSerial {
        lastNavSerial = props.navSerial
        if let activeEntry = entries[currentActiveId] {
          if props.navAction == "back", activeEntry.webView.canGoBack {
            activeEntry.webView.goBack()
          } else if props.navAction == "reload" {
            activeEntry.webView.reload()
          }
        }
      }
    } else {
      lastNavSerial = props.navSerial
    }
  }

  override func destroy() {
    for (_, entry) in entries {
      entry.teardown()
    }
    entries.removeAll()
  }
}
