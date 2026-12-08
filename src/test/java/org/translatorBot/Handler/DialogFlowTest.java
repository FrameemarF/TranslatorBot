package org.translatorBot.Handler;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.translatorBot.Language;
import org.translatorBot.Session.Session;
import org.translatorBot.Ui;

/**
 * Модульные тесты для {@link DialogFlow}.
 */
class DialogFlowTest {

    private final long chatId = 100L;

    private Ui ui;
    private Session session;
    private DialogFlow flow;

    @BeforeEach
    void setUp() {
        ui = new Ui();
        session = new Session();
        flow = new DialogFlow(ui);
    }

    @Test
    void showMenuResetsSessionAndReturnsStartText() {
        session.setState(Session.State.WAITING_TEXT);
        Reply reply = flow.showMenu(chatId, session);
        Assertions.assertEquals(Session.State.IDLE, session.getState());
        Assertions.assertEquals(ui.start, reply.text());
        Assertions.assertNotNull(reply.keyboard());
    }

    @Test
    void showHelpReturnsHelpText() {
        Reply reply = flow.showHelp(chatId);
        Assertions.assertEquals(ui.help, reply.text());
        Assertions.assertNull(reply.keyboard());
    }

    @Test
    void showUnknownReturnsUnknownText() {
        Reply reply = flow.showUnknown(chatId);
        Assertions.assertEquals(ui.unknownCmd, reply.text());
    }

    @Test
    void showUnknownAndHelpCombinesTexts() {
        Reply reply = flow.showUnknownAndHelp(chatId);
        Assertions.assertEquals(ui.unknownCmd + "\n\n" + ui.help, reply.text());
    }

    @Test
    void showUseStartReturnsTextAndMenu() {
        Reply reply = flow.showUseStart(chatId);
        Assertions.assertEquals(ui.useStart, reply.text());
        Assertions.assertNotNull(reply.keyboard());
    }

    @Test
    void showUnsupportedMaterialReturnsText() {
        Reply reply = flow.showUnsupportedMaterial(chatId);
        Assertions.assertEquals(ui.unsupportedMaterial, reply.text());
    }

    @Test
    void startSourceChoiceResetsSessionAndReturnsSourceKeyboard() {
        Reply reply = flow.startSourceChoice(chatId, session);
        Assertions.assertEquals(Session.State.CHOOSING_SOURCE, session.getState());
        Assertions.assertNotNull(reply.keyboard());
    }

    @Test
    void startTranslationUsesDefaultTarget() {
        session.setTarget(Language.DE);
        flow.startTranslation(chatId, session, Language.EN);
        Assertions.assertEquals(Language.EN, session.getTarget());
        Assertions.assertEquals(Session.State.CHOOSING_SOURCE, session.getState());
    }

    @Test
    void pickSourceSavesSourceAndReturnsTargetKeyboard() {
        flow.pickSource(chatId, session, Language.DE);
        Assertions.assertEquals(Language.DE, session.getSource());
        Assertions.assertEquals(Session.State.CHOOSING_TARGET, session.getState());
    }

    @Test
    void pickTargetWithDifferentLanguagesSavesAndAsksForText() {
        session.setSource(Language.DE);
        flow.pickTarget(chatId, session, Language.FR);
        Assertions.assertEquals(Language.FR, session.getTarget());
        Assertions.assertEquals(Session.State.WAITING_TEXT, session.getState());
    }

    @Test
    void pickTargetWithSameLanguageRejectsAndReturnsWarning() {
        session.setSource(Language.DE);
        session.setState(Session.State.CHOOSING_TARGET);
        Reply reply = flow.pickTarget(chatId, session, Language.DE);
        Assertions.assertNull(session.getTarget());
        Assertions.assertEquals(ui.sameLanguages, reply.text());
    }

    @Test
    void askForTextChangesStateAndReturnsText() {
        Reply reply = flow.askForText(chatId, session);
        Assertions.assertEquals(Session.State.WAITING_TEXT, session.getState());
        Assertions.assertEquals(ui.askText, reply.text());
    }

    @Test
    void goBackFromWaitingTextGoesToTargetChoice() {
        session.setState(Session.State.WAITING_TEXT);
        flow.goBack(chatId, session);
        Assertions.assertEquals(Session.State.CHOOSING_TARGET, session.getState());
    }

    @Test
    void goBackFromChoosingTargetGoesToSourceChoice() {
        session.setState(Session.State.CHOOSING_TARGET);
        flow.goBack(chatId, session);
        Assertions.assertEquals(Session.State.CHOOSING_SOURCE, session.getState());
    }

    @Test
    void goBackFromIdleResetsAndGoesToMenu() {
        session.setState(Session.State.IDLE);
        Reply reply = flow.goBack(chatId, session);
        Assertions.assertEquals(Session.State.IDLE, session.getState());
        Assertions.assertEquals(ui.backToMenu, reply.text());
    }
}
