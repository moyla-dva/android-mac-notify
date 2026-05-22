import SwiftUI

struct RelayInsetDivider: View {
    var body: some View {
        Divider()
            .overlay(RelayMacTheme.border)
            .padding(.leading, 34)
    }
}

struct RelaySectionHeader: View {
    let title: String
    var detail: String?

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 8) {
            Text(title)
                .font(.headline)

            if let detail {
                Text(detail)
                    .font(.caption)
                    .foregroundStyle(RelayMacTheme.secondaryText)
                    .lineLimit(1)
                    .truncationMode(.middle)
            }

            Spacer()
        }
    }
}

struct RelayEmptyState: View {
    let systemImage: String
    let title: String
    let message: String

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: systemImage)
                .foregroundStyle(RelayMacTheme.secondaryText)
                .frame(width: 24)

            VStack(alignment: .leading, spacing: 3) {
                Text(title)
                    .font(.callout.weight(.semibold))
                Text(message)
                    .font(.callout)
                    .foregroundStyle(RelayMacTheme.secondaryText)
            }

            Spacer()
        }
        .padding(14)
        .background(RelayMacTheme.surface, in: RoundedRectangle(cornerRadius: 8))
    }
}
