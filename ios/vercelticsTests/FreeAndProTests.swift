import XCTest
@testable import verceltics

/// The rules in docs/free-and-pro.md that don't need a store or a network.
@MainActor
final class FreeAndProTests: XCTestCase {
    // MARK: Changes

    func testChangesWaitForAPurchaseAndThenContinue() {
        let paywall = PaywallManager.withoutRevenueCatForTesting()
        let actions = ProActions(paywall: paywall)
        var runs = 0

        actions.require { runs += 1 }
        XCTAssertEqual(runs, 0)
        XCTAssertTrue(actions.isPaywallPresented)

        paywall.hasActiveEntitlement = true
        actions.isPaywallPresented = false
        actions.paywallDidDismiss()
        XCTAssertEqual(runs, 1)

        actions.paywallDidDismiss()
        XCTAssertEqual(runs, 1, "the action runs once")
    }

    func testClosingThePlansForgetsTheChange() {
        let paywall = PaywallManager.withoutRevenueCatForTesting()
        let actions = ProActions(paywall: paywall)
        var runs = 0

        actions.require { runs += 1 }
        actions.isPaywallPresented = false
        actions.paywallDidDismiss()
        paywall.hasActiveEntitlement = true
        actions.paywallDidDismiss()

        XCTAssertEqual(runs, 0)
    }

    func testProRunsChangesAtOnce() {
        let paywall = PaywallManager.withoutRevenueCatForTesting()
        paywall.hasActiveEntitlement = true
        let actions = ProActions(paywall: paywall)
        var runs = 0

        actions.require { runs += 1 }

        XCTAssertEqual(runs, 1)
        XCTAssertFalse(actions.isPaywallPresented)
    }

    func testWithoutAPaywallChangesStayLocked() {
        let actions = ProActions()
        var runs = 0

        actions.require { runs += 1 }

        XCTAssertEqual(runs, 0)
        XCTAssertTrue(actions.isPaywallPresented)
    }

    // MARK: Accounts

    func testFreeHoldsOneAccountPerWorkspace() {
        XCTAssertTrue(AccountLimit.allowsNewAccount(connected: 0, hasProAccess: false))
        XCTAssertFalse(AccountLimit.allowsNewAccount(connected: 1, hasProAccess: false))
        XCTAssertFalse(AccountLimit.allowsNewAccount(connected: 4, hasProAccess: false))
        XCTAssertTrue(AccountLimit.allowsNewAccount(connected: 4, hasProAccess: true))
    }

    func testStoresStartWithoutProAndKeepEverySavedAccount() {
        let accounts = [
            VercelAccount(name: "First", token: "fixture-one"),
            VercelAccount(name: "Second", token: "fixture-two"),
        ]
        let store = AuthManager(ephemeralAccounts: accounts)

        XCTAssertFalse(store.hasProAccess)
        XCTAssertEqual(store.accounts, accounts)
        store.switchAccount(to: accounts[1].id)
        XCTAssertEqual(store.activeAccount, accounts[1])
    }

    func testANewTokenOfTheSamePersonReplacesTheSavedOneOnlyWhenThereIsNoRoom() {
        let saved = VercelAccount(name: "Juniper", token: "old", providerUserId: "user-1")
        let match = { (token: String, user: String?, pro: Bool) in
            AuthManager.matchingVercelAccountIndex(in: [saved], token: token, userID: user, hasProAccess: pro)
        }

        XCTAssertEqual(match("old", nil, false), 0, "the same token is always an update")
        XCTAssertEqual(match("new", "user-1", false), 0)
        XCTAssertNil(match("new", "user-2", false), "someone else's token never replaces an account")
        XCTAssertNil(match("new", nil, false))
        XCTAssertNil(match("new", "user-1", true), "Pro keeps one account per token, as before")
    }

    // MARK: SQL

    func testReadingStatements() {
        for sql in [
            "SELECT * FROM users",
            "  select 1;  ",
            "SELECT name FROM t WHERE note = 'a; DELETE FROM t';",
            "EXPLAIN QUERY PLAN SELECT 1",
            "-- count rows\nSELECT count(*) FROM t;",
            "/* a; b */ SELECT 1; -- done",
            "SELECT 'it''s fine'",
            "SELECT [odd;name] FROM t",
        ] {
            XCTAssertTrue(SQLStatement.isReadOnly(sql), sql)
        }
    }

    func testEverythingElseCountsAsAWrite() {
        for sql in [
            "",
            ";",
            "-- nothing here",
            "DELETE FROM users",
            "INSERT INTO t VALUES (1)",
            "PRAGMA user_version = 3",
            "WITH old AS (SELECT 1) DELETE FROM t",
            "SELECT 1; DROP TABLE users",
            "SELECT 1; -- ok\nDROP TABLE users;",
            "SELECT 'unfinished; DROP TABLE users",
            "SELECT 1 /* unfinished",
            "SELECTED",
        ] {
            XCTAssertFalse(SQLStatement.isReadOnly(sql), sql)
        }
    }

    // MARK: Comeback offer

    func testWhoCanComeBack() {
        let ends = Date(timeIntervalSince1970: 1_800_000_000)
        let resolve = { (active: Bool, lifetime: Bool, granted: Bool, canceled: Bool) in
            ProMembership.resolve(
                isActive: active, isLifetime: lifetime, isGranted: granted, wasCanceled: canceled, expirationDate: ends
            )
        }

        XCTAssertEqual(resolve(true, false, false, false), .active)
        XCTAssertEqual(resolve(true, false, false, true), .ending(ends))
        XCTAssertEqual(resolve(false, false, false, true), .lapsed)
        XCTAssertEqual(resolve(false, false, false, false), .lapsed)
        XCTAssertEqual(resolve(true, true, false, false), .lifetime)
        XCTAssertEqual(resolve(false, true, false, false), .none, "a refunded lifetime purchase isn't a subscription")
        XCTAssertEqual(resolve(true, false, true, true), .active, "granted access was never bought")
        XCTAssertEqual(resolve(false, false, true, false), .none)

        XCTAssertTrue(ProMembership.ending(ends).isEligibleForComeback)
        XCTAssertTrue(ProMembership.lapsed.isEligibleForComeback)
        for state in [ProMembership.none, .active, .lifetime] {
            XCTAssertFalse(state.isEligibleForComeback)
        }
    }

    func testComebackPurchaseNeedsASignedOffer() async {
        let paywall = PaywallManager.withoutRevenueCatForTesting()
        paywall.comebackOffer = ComebackOffer(price: "$7.99", promotionalOffer: nil)

        let succeeded = await paywall.purchaseComeback()

        XCTAssertFalse(succeeded)
        XCTAssertNotNil(paywall.error)
        XCTAssertFalse(paywall.hasActiveSubscription)
    }
}
