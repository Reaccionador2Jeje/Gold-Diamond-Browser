import SwiftUI
import WebKit

@main
struct GoldDiamondBrowserApp: App {
    var body: some Scene {
        WindowGroup {
            BrowserView()
                .preferredColorScheme(.dark)
        }
    }
}

struct BrowserView: View {
    @State private var address = ""
    @State private var currentURL = URL(string: "https://reaccionador2jeje.github.io/Gold-Diamond-Browser/")!
    @State private var pageTitle = "Gold & Diamond"
    @State private var canGoBack = false
    @State private var canGoForward = false
    @State private var webView = WKWebView()
    @State private var isLoading = false

    private let gold = Color(red: 0.90, green: 0.72, blue: 0.36)
    private let cyan = Color(red: 0.46, green: 0.84, blue: 0.90)
    private let graphite = Color(red: 0.045, green: 0.055, blue: 0.075)

    var body: some View {
        VStack(spacing: 0) {
            HStack(spacing: 8) {
                Button { if webView.canGoBack { webView.goBack() } } label: {
                    Image(systemName: "chevron.left")
                }.disabled(!canGoBack)
                Button { if webView.canGoForward { webView.goForward() } } label: {
                    Image(systemName: "chevron.right")
                }.disabled(!canGoForward)
                Button { webView.reload() } label: {
                    Image(systemName: "arrow.clockwise")
                }
                Spacer()
                Text("GOLD & DIAMOND")
                    .font(.system(size: 12, weight: .bold, design: .rounded))
                    .tracking(1.4)
                    .foregroundStyle(gold)
                Spacer()
            }
            .buttonStyle(.plain)
            .foregroundStyle(.white)
            .padding(.horizontal, 14)
            .padding(.vertical, 12)
            .background(graphite)

            HStack(spacing: 8) {
                Image(systemName: "magnifyingglass")
                    .foregroundStyle(cyan)
                TextField("Search or enter website", text: $address)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                    .keyboardType(.URL)
                    .submitLabel(.go)
                    .onSubmit(navigate)
                    .foregroundStyle(.white)
                Button("GO", action: navigate)
                    .font(.system(size: 12, weight: .bold))
                    .foregroundStyle(gold)
            }
            .padding(.horizontal, 12)
            .frame(height: 44)
            .background(Color(red: 0.10, green: 0.12, blue: 0.16))
            .clipShape(RoundedRectangle(cornerRadius: 12))
            .padding(.horizontal, 10)
            .padding(.vertical, 8)
            .background(graphite)

            if isLoading {
                ProgressView()
                    .tint(cyan)
                    .frame(height: 2)
            } else {
                Rectangle().fill(cyan.opacity(0.35)).frame(height: 2)
            }

            WebViewContainer(webView: webView, onUpdate: updateState)
                .background(.white)
        }
        .background(graphite.ignoresSafeArea())
        .onAppear {
            webView.navigationDelegate = WebViewDelegate(
                onChange: { title, url, loading, back, forward in
                    pageTitle = title
                    if let url { currentURL = url; address = url.absoluteString }
                    isLoading = loading
                    canGoBack = back
                    canGoForward = forward
                }
            )
            webView.load(URLRequest(url: currentURL))
        }
    }

    private func navigate() {
        let value = address.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !value.isEmpty else { return }
        let destination: URL?
        if let parsed = URL(string: value), let scheme = parsed.scheme, ["http", "https"].contains(scheme) {
            destination = parsed
        } else if value.contains(".") && !value.contains(" ") {
            destination = URL(string: "https://" + value)
        } else {
            let query = value.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? value
            destination = URL(string: "https://www.google.com/search?q=" + query)
        }
        if let destination { webView.load(URLRequest(url: destination)) }
    }

    private func updateState() {
        canGoBack = webView.canGoBack
        canGoForward = webView.canGoForward
    }
}

struct WebViewContainer: UIViewRepresentable {
    let webView: WKWebView
    let onUpdate: () -> Void

    func makeUIView(context: Context) -> WKWebView {
        webView.allowsBackForwardNavigationGestures = true
        webView.scrollView.contentInsetAdjustmentBehavior = .never
        return webView
    }

    func updateUIView(_ uiView: WKWebView, context: Context) {
        onUpdate()
    }
}

final class WebViewDelegate: NSObject, WKNavigationDelegate {
    let onChange: (String, URL?, Bool, Bool, Bool) -> Void

    init(onChange: @escaping (String, URL?, Bool, Bool, Bool) -> Void) {
        self.onChange = onChange
    }

    func webView(_ webView: WKWebView, didStartProvisionalNavigation navigation: WKNavigation!) {
        publish(webView, loading: true)
    }

    func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) {
        publish(webView, loading: false)
    }

    func webView(_ webView: WKWebView, didFail navigation: WKNavigation!, withError error: Error) {
        publish(webView, loading: false)
    }

    func webView(_ webView: WKWebView, didFailProvisionalNavigation navigation: WKNavigation!, withError error: Error) {
        publish(webView, loading: false)
    }

    private func publish(_ webView: WKWebView, loading: Bool) {
        onChange(webView.title ?? "Gold & Diamond", webView.url, loading, webView.canGoBack, webView.canGoForward)
    }
}
