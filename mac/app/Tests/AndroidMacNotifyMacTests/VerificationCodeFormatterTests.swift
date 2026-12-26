import Testing
@testable import AndroidMacNotifyMac

struct VerificationCodeFormatterTests {
    @Test
    func testSixDigitCodeGroupsThreeAndThree() {
        #expect(VerificationCodeFormatter.groupedDisplay("727520") == "727 520")
        #expect(VerificationCodeFormatter.groupedDisplay(" 004488 ") == "004 488")
    }

    @Test
    func testEightDigitCodeGroupsFourAndFour() {
        #expect(VerificationCodeFormatter.groupedDisplay("12345678") == "1234 5678")
    }

    @Test
    func testFourDigitAndAlphanumericCodesStayCompact() {
        #expect(VerificationCodeFormatter.groupedDisplay("4829") == "4829")
        #expect(VerificationCodeFormatter.groupedDisplay("AB12") == "AB12")
    }
}
