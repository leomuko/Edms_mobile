package com.edmsplus.mobile.core.navigation

import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

/**
 * Polymorphic registration of every [EdmsKey], needed to save back stacks across process death.
 * Reflection-free, so it also works on iOS. A host test fails when a key is missing here.
 */
val NavKeySerializersModule: SerializersModule = SerializersModule {
    polymorphic(NavKey::class) {
        subclass(SignIn::class)
        subclass(Register::class)
        subclass(ForgotPassword::class)
        subclass(CheckEmail::class)
        subclass(SelectWorkspace::class)
        subclass(AppLock::class)
        subclass(DemoControls::class)
        subclass(DocumentsRoot::class)
        subclass(Folder::class)
        subclass(FileDetail::class)
        subclass(Preview::class)
        subclass(Upload::class)
        subclass(ScanDocument::class)
        subclass(Search::class)
        subclass(FolderPicker::class)
        subclass(HomeRoot::class)
        subclass(NeedsAction::class)
        subclass(Notifications::class)
        subclass(InboxRoot::class)
        subclass(MemoDetail::class)
        subclass(NewMemo::class)
        subclass(LetterDetail::class)
        subclass(CircularDetail::class)
        subclass(Conversations::class)
        subclass(Chat::class)
        subclass(NewMessage::class)
        subclass(NewGroup::class)
        subclass(ConversationInfo::class)
        subclass(Calendar::class)
        subclass(EventDetail::class)
        subclass(EventEdit::class)
        subclass(Meetings::class)
        subclass(MeetingDetail::class)
        subclass(MoreRoot::class)
        subclass(Profile::class)
        subclass(MySignature::class)
        subclass(NotificationPreferences::class)
        subclass(Appearance::class)
        subclass(AppLockSettings::class)
        subclass(TaskDetail::class)
        subclass(TaskEdit::class)
        subclass(WebSignInOverview::class)
        subclass(WebSignInSetup::class)
        subclass(WebSignInRequest::class)
        subclass(OfflineCode::class)
        subclass(WebSignInDevices::class)
        subclass(WebSignInHistory::class)
        subclass(BackupCodes::class)
        subclass(WorkRoot::class)
        subclass(WorkflowDetail::class)
        subclass(SignDocument::class)
        subclass(CreateSignature::class)
        subclass(Teams::class)
        subclass(TeamDetail::class)
        subclass(NewTeam::class)
        subclass(OutOfOffice::class)
        subclass(NewDelegation::class)
        subclass(RecycleBin::class)
        subclass(Assistant::class)
    }
}

/** Pass to `rememberNavBackStack` so back stacks of [EdmsKey]s survive process death. */
val NavKeySavedStateConfiguration: SavedStateConfiguration = SavedStateConfiguration {
    serializersModule = NavKeySerializersModule
}
