import SwiftUI
import shared

enum BeMeIOSTab: String, CaseIterable {
    case feed = "Feed"
    case explore = "Explore"
    case vanity = "Vanity"
    case inbox = "Inbox"

    var icon: String {
        switch self {
        case .feed: return "sparkles"
        case .explore: return "magnifyingglass"
        case .vanity: return "bookmark"
        case .inbox: return "bubble.left"
        }
    }
}

struct ContentView: View {
    @State private var selectedTab: BeMeIOSTab = .feed
    @State private var feedMode: Int = 0 // 0 = For You, 1 = Following
    @State private var searchText: String = ""
    @State private var showingProfile: Bool = false

    private let rankingAlgorithm = ChronologicalUniversalFeedAlgorithm()

    var body: some View {
        NavigationStack {
            TabView(selection: $selectedTab) {
                FeedTabView(feedMode: $feedMode)
                    .tabItem {
                        Label(BeMeIOSTab.feed.rawValue, systemImage: BeMeIOSTab.feed.icon)
                    }
                    .tag(BeMeIOSTab.feed)

                ExploreTabView(searchText: $searchText)
                    .tabItem {
                        Label(BeMeIOSTab.explore.rawValue, systemImage: BeMeIOSTab.explore.icon)
                    }
                    .tag(BeMeIOSTab.explore)

                VanityTabView()
                    .tabItem {
                        Label(BeMeIOSTab.vanity.rawValue, systemImage: BeMeIOSTab.vanity.icon)
                    }
                    .tag(BeMeIOSTab.vanity)

                InboxTabView()
                    .tabItem {
                        Label(BeMeIOSTab.inbox.rawValue, systemImage: BeMeIOSTab.inbox.icon)
                    }
                    .tag(BeMeIOSTab.inbox)
            }
            .background(BeMeTheme.alabaster)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .navigationBarLeading) {
                    Text("BeMe")
                        .font(.system(size: 24, weight: .bold))
                        .foregroundColor(BeMeTheme.champagneGold)
                }
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button(action: { showingProfile = true }) {
                        Circle()
                            .stroke(BeMeTheme.champagneGold, lineWidth: 1.5)
                            .background(Circle().fill(BeMeTheme.surfaceLow))
                            .frame(width: 36, height: 36)
                            .overlay(
                                Text("BM")
                                    .font(.system(size: 12, weight: .bold))
                                    .foregroundColor(BeMeTheme.champagneGold)
                            )
                    }
                }
            }
            .sheet(isPresented: $showingProfile) {
                ProfileSheetView()
            }
        }
    }
}

struct FeedTabView: View {
    @Binding var feedMode: Int

    var body: some View {
        VStack(spacing: 12) {
            HStack(spacing: 8) {
                Button(action: { feedMode = 0 }) {
                    Text("For You")
                        .font(.system(size: 13, weight: .bold))
                        .padding(.horizontal, 16)
                        .padding(.vertical, 8)
                        .background(feedMode == 0 ? BeMeTheme.champagneGold : BeMeTheme.surfaceLow)
                        .foregroundColor(feedMode == 0 ? .white : BeMeTheme.textSecondary)
                        .clipShape(Capsule())
                }
                Button(action: { feedMode = 1 }) {
                    Text("Following")
                        .font(.system(size: 13, weight: .bold))
                        .padding(.horizontal, 16)
                        .padding(.vertical, 8)
                        .background(feedMode == 1 ? BeMeTheme.champagneGold : BeMeTheme.surfaceLow)
                        .foregroundColor(feedMode == 1 ? .white : BeMeTheme.textSecondary)
                        .clipShape(Capsule())
                }
                Spacer()
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)

            ScrollView {
                VStack(spacing: 16) {
                    Text("Connect Firebase iOS SDK in Xcode to stream live looks from Firestore.")
                        .font(.subheadline)
                        .foregroundColor(BeMeTheme.textMuted)
                        .multilineTextAlignment(.center)
                        .padding(28)
                        .frame(maxWidth: .infinity)
                        .background(BeMeTheme.surfaceLow)
                        .cornerRadius(20)
                        .overlay(RoundedRectangle(cornerRadius: 20).stroke(BeMeTheme.borderSubtle, lineWidth: 1))
                }
                .padding(.horizontal, 16)
            }
        }
        .background(BeMeTheme.alabaster.ignoresSafeArea())
    }
}

struct ExploreTabView: View {
    @Binding var searchText: String
    private let columns = [GridItem(.flexible(), spacing: 2), GridItem(.flexible(), spacing: 2), GridItem(.flexible(), spacing: 2)]

    var body: some View {
        VStack(spacing: 10) {
            TextField("Search looks, brands, or artists...", text: $searchText)
                .padding(12)
                .background(BeMeTheme.surfaceLow)
                .cornerRadius(999)
                .overlay(RoundedRectangle(cornerRadius: 999).stroke(BeMeTheme.borderSubtle, lineWidth: 1))
                .padding(.horizontal, 16)
                .padding(.top, 8)

            ScrollView {
                LazyVGrid(columns: columns, spacing: 2) {
                    ForEach(0..<9, id: \.self) { _ in
                        Rectangle()
                            .fill(BeMeTheme.surfaceMid)
                            .aspectRatio(0.8, contentMode: .fill)
                    }
                }
            }
        }
        .background(BeMeTheme.alabaster.ignoresSafeArea())
    }
}

struct VanityTabView: View {
    var body: some View {
        ScrollView {
            VStack(spacing: 14) {
                Text("My Vanity Shelf")
                    .font(.headline)
                    .foregroundColor(BeMeTheme.textPrimary)
                Text("Save tagged beauty products from any look to access shade details and direct retailer links here.")
                    .font(.footnote)
                    .foregroundColor(BeMeTheme.textMuted)
                    .multilineTextAlignment(.center)
            }
            .padding(28)
            .frame(maxWidth: .infinity)
            .background(BeMeTheme.surfaceLow)
            .cornerRadius(20)
            .overlay(RoundedRectangle(cornerRadius: 20).stroke(BeMeTheme.borderSubtle, lineWidth: 1))
            .padding(16)
        }
        .background(BeMeTheme.alabaster.ignoresSafeArea())
    }
}

struct InboxTabView: View {
    var body: some View {
        ScrollView {
            VStack(spacing: 12) {
                Text("Direct Messages")
                    .font(.headline)
                    .foregroundColor(BeMeTheme.textPrimary)
                Text("Real-time creator conversations sync via Firestore threads.")
                    .font(.footnote)
                    .foregroundColor(BeMeTheme.textMuted)
                    .multilineTextAlignment(.center)
            }
            .padding(28)
            .frame(maxWidth: .infinity)
            .background(BeMeTheme.surfaceLow)
            .cornerRadius(20)
            .overlay(RoundedRectangle(cornerRadius: 20).stroke(BeMeTheme.borderSubtle, lineWidth: 1))
            .padding(16)
        }
        .background(BeMeTheme.alabaster.ignoresSafeArea())
    }
}

struct ProfileSheetView: View {
    @Environment(\.dismiss) private var dismiss
    @State private var selectedSegment = 0

    var body: some View {
        NavigationStack {
            VStack(spacing: 16) {
                Picker("Grid", selection: $selectedSegment) {
                    Text("Posts").tag(0)
                    Text("Saved").tag(1)
                }
                .pickerStyle(.segmented)
                .padding(.horizontal, 16)

                Spacer()
                Text(selectedSegment == 0 ? "Your published looks" : "Your saved posts")
                    .foregroundColor(BeMeTheme.textMuted)
                Spacer()
            }
            .padding(.top, 20)
            .background(BeMeTheme.alabaster.ignoresSafeArea())
            .navigationTitle("Profile")
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button("Done") { dismiss() }
                        .foregroundColor(BeMeTheme.champagneGold)
                }
            }
        }
    }
}
