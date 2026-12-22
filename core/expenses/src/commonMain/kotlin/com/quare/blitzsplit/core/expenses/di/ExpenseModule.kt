package com.quare.blitzsplit.core.expenses.di

import com.quare.blitzsplit.core.expenses.billmenu.BillMenuUseCases
import com.quare.blitzsplit.core.expenses.customcolor.CustomColorUseCases
import com.quare.blitzsplit.core.expenses.data.datasource.AppCategoryColorLocalDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.BillAttachmentLocalDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.BillAttachmentRemoteDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.BillCommentLocalDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.BillCommentRemoteDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.BillShareLinkRemoteDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.CategoryTermLocalDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.CategoryTermRemoteDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.CustomColorLocalDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.CustomColorRemoteDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.ExpenseLocalDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.ExpenseRemoteDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.GroupCategoryLocalDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.GroupCategoryRemoteDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.PayingMethodLocalDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.PayingMethodRemoteDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.ReceiptRemoteDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.RoomAppCategoryColorLocalDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.RoomBillAttachmentLocalDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.RoomBillCommentLocalDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.RoomCategoryTermLocalDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.RoomCustomColorLocalDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.RoomExpenseLocalDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.RoomGroupCategoryLocalDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.RoomPayingMethodLocalDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.RoomSettlementLocalDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.SettlementLocalDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.SettlementRemoteDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.SupabaseBillAttachmentRemoteDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.SupabaseBillCommentRemoteDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.SupabaseBillShareLinkRemoteDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.SupabaseCategoryTermRemoteDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.SupabaseCustomColorRemoteDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.SupabaseExpenseRemoteDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.SupabaseGroupCategoryRemoteDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.SupabasePayingMethodRemoteDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.SupabaseReceiptRemoteDataSource
import com.quare.blitzsplit.core.expenses.data.datasource.SupabaseSettlementRemoteDataSource
import com.quare.blitzsplit.core.expenses.data.mapper.BillAttachmentMapper
import com.quare.blitzsplit.core.expenses.data.mapper.BillAttachmentMapperImpl
import com.quare.blitzsplit.core.expenses.data.mapper.BillCommentMapper
import com.quare.blitzsplit.core.expenses.data.mapper.BillCommentMapperImpl
import com.quare.blitzsplit.core.expenses.data.mapper.CategoryTermMapper
import com.quare.blitzsplit.core.expenses.data.mapper.CategoryTermMapperImpl
import com.quare.blitzsplit.core.expenses.data.mapper.CustomColorMapper
import com.quare.blitzsplit.core.expenses.data.mapper.CustomColorMapperImpl
import com.quare.blitzsplit.core.expenses.data.mapper.ExpenseMapper
import com.quare.blitzsplit.core.expenses.data.mapper.ExpenseMapperImpl
import com.quare.blitzsplit.core.expenses.data.mapper.GroupCategoryMapper
import com.quare.blitzsplit.core.expenses.data.mapper.GroupCategoryMapperImpl
import com.quare.blitzsplit.core.expenses.data.mapper.PayingMethodMapper
import com.quare.blitzsplit.core.expenses.data.mapper.PayingMethodMapperImpl
import com.quare.blitzsplit.core.expenses.data.mapper.ReceiptMapper
import com.quare.blitzsplit.core.expenses.data.mapper.ReceiptMapperImpl
import com.quare.blitzsplit.core.expenses.data.mapper.SettlementMapper
import com.quare.blitzsplit.core.expenses.data.mapper.SettlementMapperImpl
import com.quare.blitzsplit.core.expenses.data.mapper.SharedBillMapper
import com.quare.blitzsplit.core.expenses.data.mapper.SharedBillMapperImpl
import com.quare.blitzsplit.core.expenses.data.repository.BillAttachmentRepositoryImpl
import com.quare.blitzsplit.core.expenses.data.repository.BillCommentRepositoryImpl
import com.quare.blitzsplit.core.expenses.data.repository.BillShareLinkRepositoryImpl
import com.quare.blitzsplit.core.expenses.data.repository.CategoryRepositoryImpl
import com.quare.blitzsplit.core.expenses.data.repository.CategoryTermRepositoryImpl
import com.quare.blitzsplit.core.expenses.data.repository.CustomColorRepositoryImpl
import com.quare.blitzsplit.core.expenses.data.repository.ExpenseRepositoryImpl
import com.quare.blitzsplit.core.expenses.data.repository.InMemoryCategoryTeachRepository
import com.quare.blitzsplit.core.expenses.data.repository.InMemoryDeletedBillRepository
import com.quare.blitzsplit.core.expenses.data.repository.InMemoryPickedReceiptRepository
import com.quare.blitzsplit.core.expenses.data.repository.InMemoryRecordedPaymentRepository
import com.quare.blitzsplit.core.expenses.data.repository.PayingMethodRepositoryImpl
import com.quare.blitzsplit.core.expenses.data.repository.ReceiptRepositoryImpl
import com.quare.blitzsplit.core.expenses.data.repository.SettlementRepositoryImpl
import com.quare.blitzsplit.core.expenses.domain.model.CurrentTimeZone
import com.quare.blitzsplit.core.expenses.domain.repository.BillAttachmentRepository
import com.quare.blitzsplit.core.expenses.domain.repository.BillCommentRepository
import com.quare.blitzsplit.core.expenses.domain.repository.BillShareLinkRepository
import com.quare.blitzsplit.core.expenses.domain.repository.CategoryRepository
import com.quare.blitzsplit.core.expenses.domain.repository.CategoryTeachRepository
import com.quare.blitzsplit.core.expenses.domain.repository.CategoryTermRepository
import com.quare.blitzsplit.core.expenses.domain.repository.CustomColorRepository
import com.quare.blitzsplit.core.expenses.domain.repository.DeletedBillRepository
import com.quare.blitzsplit.core.expenses.domain.repository.ExpenseRepository
import com.quare.blitzsplit.core.expenses.domain.repository.PayingMethodRepository
import com.quare.blitzsplit.core.expenses.domain.repository.PickedReceiptRepository
import com.quare.blitzsplit.core.expenses.domain.repository.ReceiptRepository
import com.quare.blitzsplit.core.expenses.domain.repository.RecordedPaymentRepository
import com.quare.blitzsplit.core.expenses.domain.repository.SettlementRepository
import com.quare.blitzsplit.core.expenses.domain.usecase.AddBillComment
import com.quare.blitzsplit.core.expenses.domain.usecase.AddCustomColor
import com.quare.blitzsplit.core.expenses.domain.usecase.AttachBillImage
import com.quare.blitzsplit.core.expenses.domain.usecase.CommentOnSharedBill
import com.quare.blitzsplit.core.expenses.domain.usecase.ConsumeCategoryTeachOffer
import com.quare.blitzsplit.core.expenses.domain.usecase.ConsumeDeletedBillNotice
import com.quare.blitzsplit.core.expenses.domain.usecase.ConsumeRecordedPayment
import com.quare.blitzsplit.core.expenses.domain.usecase.CreateExpense
import com.quare.blitzsplit.core.expenses.domain.usecase.DeleteBillComment
import com.quare.blitzsplit.core.expenses.domain.usecase.DeleteCustomColor
import com.quare.blitzsplit.core.expenses.domain.usecase.DeleteExpense
import com.quare.blitzsplit.core.expenses.domain.usecase.DeleteGroupCategory
import com.quare.blitzsplit.core.expenses.domain.usecase.DeletePayingMethod
import com.quare.blitzsplit.core.expenses.domain.usecase.DeleteSettlement
import com.quare.blitzsplit.core.expenses.domain.usecase.DeleteSharedBillComment
import com.quare.blitzsplit.core.expenses.domain.usecase.DisableBillShareLink
import com.quare.blitzsplit.core.expenses.domain.usecase.EditBillComment
import com.quare.blitzsplit.core.expenses.domain.usecase.EditSharedBillComment
import com.quare.blitzsplit.core.expenses.domain.usecase.ExportGroup
import com.quare.blitzsplit.core.expenses.domain.usecase.FindCustomColorUser
import com.quare.blitzsplit.core.expenses.domain.usecase.GetRecentGroupId
import com.quare.blitzsplit.core.expenses.domain.usecase.HoldPickedReceipt
import com.quare.blitzsplit.core.expenses.domain.usecase.LikeBillComment
import com.quare.blitzsplit.core.expenses.domain.usecase.LikeSharedBillComment
import com.quare.blitzsplit.core.expenses.domain.usecase.LoadBillAttachmentImage
import com.quare.blitzsplit.core.expenses.domain.usecase.LoadBillAttachmentUrls
import com.quare.blitzsplit.core.expenses.domain.usecase.LoadBillShareLink
import com.quare.blitzsplit.core.expenses.domain.usecase.LoadSharedBill
import com.quare.blitzsplit.core.expenses.domain.usecase.LocateBill
import com.quare.blitzsplit.core.expenses.domain.usecase.MarkBillPayingMethod
import com.quare.blitzsplit.core.expenses.domain.usecase.NoticeBillGone
import com.quare.blitzsplit.core.expenses.domain.usecase.ObserveBalanceSnapshot
import com.quare.blitzsplit.core.expenses.domain.usecase.ObserveBillAttachments
import com.quare.blitzsplit.core.expenses.domain.usecase.ObserveBillComments
import com.quare.blitzsplit.core.expenses.domain.usecase.ObserveBillDeletion
import com.quare.blitzsplit.core.expenses.domain.usecase.ObserveBillPayingMethod
import com.quare.blitzsplit.core.expenses.domain.usecase.ObserveCategoryMap
import com.quare.blitzsplit.core.expenses.domain.usecase.ObserveCategoryTeachOffer
import com.quare.blitzsplit.core.expenses.domain.usecase.ObserveCategoryTree
import com.quare.blitzsplit.core.expenses.domain.usecase.ObserveCustomColors
import com.quare.blitzsplit.core.expenses.domain.usecase.ObserveDeletedBillNotice
import com.quare.blitzsplit.core.expenses.domain.usecase.ObserveExpense
import com.quare.blitzsplit.core.expenses.domain.usecase.ObserveExpenses
import com.quare.blitzsplit.core.expenses.domain.usecase.ObserveGroupBalances
import com.quare.blitzsplit.core.expenses.domain.usecase.ObserveGroupsByActivity
import com.quare.blitzsplit.core.expenses.domain.usecase.ObserveGroupsMoney
import com.quare.blitzsplit.core.expenses.domain.usecase.ObserveMapCategories
import com.quare.blitzsplit.core.expenses.domain.usecase.ObserveMyExpenses
import com.quare.blitzsplit.core.expenses.domain.usecase.ObserveMyExpensesIn
import com.quare.blitzsplit.core.expenses.domain.usecase.ObservePayingMethods
import com.quare.blitzsplit.core.expenses.domain.usecase.ObservePeopleBalances
import com.quare.blitzsplit.core.expenses.domain.usecase.ObserveRecordedPayment
import com.quare.blitzsplit.core.expenses.domain.usecase.ObserveSettledUp
import com.quare.blitzsplit.core.expenses.domain.usecase.ObserveSettlements
import com.quare.blitzsplit.core.expenses.domain.usecase.OfferCategoryTeach
import com.quare.blitzsplit.core.expenses.domain.usecase.ReadReceipt
import com.quare.blitzsplit.core.expenses.domain.usecase.RecordSettlement
import com.quare.blitzsplit.core.expenses.domain.usecase.RemoveBillAttachment
import com.quare.blitzsplit.core.expenses.domain.usecase.RemoveCategoryTerm
import com.quare.blitzsplit.core.expenses.domain.usecase.RestoreCategoryMap
import com.quare.blitzsplit.core.expenses.domain.usecase.SaveCategoryTerm
import com.quare.blitzsplit.core.expenses.domain.usecase.SaveGroupCategory
import com.quare.blitzsplit.core.expenses.domain.usecase.SavePayingMethod
import com.quare.blitzsplit.core.expenses.domain.usecase.SetAppCategoryColor
import com.quare.blitzsplit.core.expenses.domain.usecase.SetBillShareLink
import com.quare.blitzsplit.core.expenses.domain.usecase.SetSimplifiesDebts
import com.quare.blitzsplit.core.expenses.domain.usecase.SettleUp
import com.quare.blitzsplit.core.expenses.domain.usecase.TakePickedReceipt
import com.quare.blitzsplit.core.expenses.domain.usecase.UpdateExpense
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.AddBillCommentUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.AddCustomColorUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.AttachBillImageUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.CommentOnSharedBillUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ConsumeCategoryTeachOfferUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ConsumeDeletedBillNoticeUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ConsumeRecordedPaymentUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.CreateExpenseUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.DeleteBillCommentUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.DeleteCustomColorUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.DeleteExpenseUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.DeleteGroupCategoryUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.DeletePayingMethodUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.DeleteSettlementUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.DeleteSharedBillCommentUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.DisableBillShareLinkUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.EditBillCommentUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.EditSharedBillCommentUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ExportGroupUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.FindCustomColorUserUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.GetRecentGroupIdUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.HoldPickedReceiptUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.LikeBillCommentUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.LikeSharedBillCommentUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.LoadBillAttachmentImageUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.LoadBillAttachmentUrlsUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.LoadBillShareLinkUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.LoadSharedBillUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.LocateBillUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.MarkBillPayingMethodUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.NoticeBillGoneUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveBalanceSnapshotUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveBillAttachmentsUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveBillCommentsUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveBillDeletionUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveBillPayingMethodUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveCategoryMapUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveCategoryTeachOfferUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveCategoryTreeUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveCustomColorsUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveDeletedBillNoticeUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveExpenseUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveExpensesUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveGroupBalancesUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveGroupsByActivityUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveGroupsMoneyUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveMapCategoriesUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveMyExpensesInUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveMyExpensesUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObservePayingMethodsUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObservePeopleBalancesUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveRecordedPaymentUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveSettledUpUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ObserveSettlementsUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.OfferCategoryTeachUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.ReadReceiptUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.RecordSettlementUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.RemoveBillAttachmentUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.RemoveCategoryTermUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.RestoreCategoryMapUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.SaveCategoryTermUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.SaveGroupCategoryUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.SavePayingMethodUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.SetAppCategoryColorUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.SetBillShareLinkUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.SetSimplifiesDebtsUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.SettleUpUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.TakePickedReceiptUseCase
import com.quare.blitzsplit.core.expenses.domain.usecase.impl.UpdateExpenseUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.datetime.TimeZoneContext
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val expenseModule = module {
    singleOf(::RoomExpenseLocalDataSource).bind<ExpenseLocalDataSource>()
    singleOf(::SupabaseExpenseRemoteDataSource).bind<ExpenseRemoteDataSource>()
    singleOf(::ExpenseMapperImpl).bind<ExpenseMapper>()
    singleOf(::ExpenseRepositoryImpl).bind<ExpenseRepository>()
    // Why: read on every call, so a device that changes time zone counts days in the new one.
    single<CurrentTimeZone> { CurrentTimeZone(TimeZoneContext.System::currentTimeZone) }
    factoryOf(::ObserveExpensesUseCase).bind<ObserveExpenses>()
    factoryOf(::ObserveMyExpensesUseCase).bind<ObserveMyExpenses>()
    factoryOf(::ObserveMyExpensesInUseCase).bind<ObserveMyExpensesIn>()
    factoryOf(::ObserveBillDeletionUseCase).bind<ObserveBillDeletion>()
    factoryOf(::BillMenuUseCases)
    factoryOf(::CustomColorUseCases)
    factoryOf(::CreateExpenseUseCase).bind<CreateExpense>()
    factoryOf(::ObserveExpenseUseCase).bind<ObserveExpense>()
    factoryOf(::UpdateExpenseUseCase).bind<UpdateExpense>()
    factoryOf(::DeleteExpenseUseCase).bind<DeleteExpense>()
    // Why: one for the whole app, since the screen that sets what it knows is not the one that reads it.
    singleOf(::InMemoryDeletedBillRepository).bind<DeletedBillRepository>()
    factoryOf(::NoticeBillGoneUseCase).bind<NoticeBillGone>()
    factoryOf(::ObserveDeletedBillNoticeUseCase).bind<ObserveDeletedBillNotice>()
    factoryOf(::ConsumeDeletedBillNoticeUseCase).bind<ConsumeDeletedBillNotice>()
    // Why: one for the whole app, since Início holds the receipt's photo and Split a bill takes it.
    singleOf(::InMemoryPickedReceiptRepository).bind<PickedReceiptRepository>()
    factoryOf(::HoldPickedReceiptUseCase).bind<HoldPickedReceipt>()
    factoryOf(::TakePickedReceiptUseCase).bind<TakePickedReceipt>()
    singleOf(::RoomSettlementLocalDataSource).bind<SettlementLocalDataSource>()
    singleOf(::SupabaseSettlementRemoteDataSource).bind<SettlementRemoteDataSource>()
    singleOf(::SettlementMapperImpl).bind<SettlementMapper>()
    singleOf(::SettlementRepositoryImpl).bind<SettlementRepository>()
    // Why: one for the whole app, since Registrar pagamento posts the notice that the screen under it shows.
    singleOf(::InMemoryRecordedPaymentRepository).bind<RecordedPaymentRepository>()
    factoryOf(::ObserveSettlementsUseCase).bind<ObserveSettlements>()
    factoryOf(::ObserveGroupBalancesUseCase).bind<ObserveGroupBalances>()
    factory<ExportGroup> {
        ExportGroupUseCase(
            groupRepository = get(),
            expenseRepository = get(),
            settlementRepository = get(),
            categoryRepository = get(),
            payingMethodRepository = get(),
            currentTimeZone = get(),
            currentTimeMillis = get(),
            encodeDispatcher = Dispatchers.Default,
        )
    }
    factoryOf(::ObserveGroupsMoneyUseCase).bind<ObserveGroupsMoney>()
    factoryOf(::ObserveGroupsByActivityUseCase).bind<ObserveGroupsByActivity>()
    factoryOf(::GetRecentGroupIdUseCase).bind<GetRecentGroupId>()
    factoryOf(::RecordSettlementUseCase).bind<RecordSettlement>()
    factoryOf(::DeleteSettlementUseCase).bind<DeleteSettlement>()
    factoryOf(::ObserveRecordedPaymentUseCase).bind<ObserveRecordedPayment>()
    factoryOf(::ConsumeRecordedPaymentUseCase).bind<ConsumeRecordedPayment>()
    factoryOf(::ObservePeopleBalancesUseCase).bind<ObservePeopleBalances>()
    factoryOf(::ObserveBalanceSnapshotUseCase).bind<ObserveBalanceSnapshot>()
    factoryOf(::SettleUpUseCase).bind<SettleUp>()
    factoryOf(::SetSimplifiesDebtsUseCase).bind<SetSimplifiesDebts>()
    factoryOf(::ObserveSettledUpUseCase).bind<ObserveSettledUp>()
    singleOf(::RoomGroupCategoryLocalDataSource).bind<GroupCategoryLocalDataSource>()
    singleOf(::RoomAppCategoryColorLocalDataSource).bind<AppCategoryColorLocalDataSource>()
    singleOf(::SupabaseGroupCategoryRemoteDataSource).bind<GroupCategoryRemoteDataSource>()
    singleOf(::GroupCategoryMapperImpl).bind<GroupCategoryMapper>()
    singleOf(::CategoryRepositoryImpl).bind<CategoryRepository>()
    factoryOf(::ObserveCategoryTreeUseCase).bind<ObserveCategoryTree>()
    factoryOf(::SaveGroupCategoryUseCase).bind<SaveGroupCategory>()
    factoryOf(::DeleteGroupCategoryUseCase).bind<DeleteGroupCategory>()
    factoryOf(::SetAppCategoryColorUseCase).bind<SetAppCategoryColor>()
    factoryOf(::ObserveMapCategoriesUseCase).bind<ObserveMapCategories>()
    singleOf(::RoomCategoryTermLocalDataSource).bind<CategoryTermLocalDataSource>()
    singleOf(::SupabaseCategoryTermRemoteDataSource).bind<CategoryTermRemoteDataSource>()
    singleOf(::CategoryTermMapperImpl).bind<CategoryTermMapper>()
    singleOf(::CategoryTermRepositoryImpl).bind<CategoryTermRepository>()
    singleOf(::RoomCustomColorLocalDataSource).bind<CustomColorLocalDataSource>()
    singleOf(::SupabaseCustomColorRemoteDataSource).bind<CustomColorRemoteDataSource>()
    singleOf(::CustomColorMapperImpl).bind<CustomColorMapper>()
    singleOf(::CustomColorRepositoryImpl).bind<CustomColorRepository>()
    factoryOf(::ObserveCustomColorsUseCase).bind<ObserveCustomColors>()
    factoryOf(::AddCustomColorUseCase).bind<AddCustomColor>()
    factoryOf(::DeleteCustomColorUseCase).bind<DeleteCustomColor>()
    factoryOf(::FindCustomColorUserUseCase).bind<FindCustomColorUser>()
    singleOf(::RoomPayingMethodLocalDataSource).bind<PayingMethodLocalDataSource>()
    singleOf(::SupabasePayingMethodRemoteDataSource).bind<PayingMethodRemoteDataSource>()
    singleOf(::PayingMethodMapperImpl).bind<PayingMethodMapper>()
    singleOf(::PayingMethodRepositoryImpl).bind<PayingMethodRepository>()
    factoryOf(::ObservePayingMethodsUseCase).bind<ObservePayingMethods>()
    factoryOf(::SavePayingMethodUseCase).bind<SavePayingMethod>()
    factoryOf(::DeletePayingMethodUseCase).bind<DeletePayingMethod>()
    factoryOf(::ObserveBillPayingMethodUseCase).bind<ObserveBillPayingMethod>()
    factoryOf(::MarkBillPayingMethodUseCase).bind<MarkBillPayingMethod>()
    factoryOf(::ObserveCategoryMapUseCase).bind<ObserveCategoryMap>()
    factoryOf(::SaveCategoryTermUseCase).bind<SaveCategoryTerm>()
    factoryOf(::RemoveCategoryTermUseCase).bind<RemoveCategoryTerm>()
    factoryOf(::RestoreCategoryMapUseCase).bind<RestoreCategoryMap>()
    // Why: one for the whole app, since Rachar conta posts the question that the group's Despesas asks.
    singleOf(::InMemoryCategoryTeachRepository).bind<CategoryTeachRepository>()
    factoryOf(::OfferCategoryTeachUseCase).bind<OfferCategoryTeach>()
    factoryOf(::ObserveCategoryTeachOfferUseCase).bind<ObserveCategoryTeachOffer>()
    factoryOf(::ConsumeCategoryTeachOfferUseCase).bind<ConsumeCategoryTeachOffer>()
    singleOf(::RoomBillCommentLocalDataSource).bind<BillCommentLocalDataSource>()
    singleOf(::SupabaseBillCommentRemoteDataSource).bind<BillCommentRemoteDataSource>()
    singleOf(::BillCommentMapperImpl).bind<BillCommentMapper>()
    singleOf(::BillCommentRepositoryImpl).bind<BillCommentRepository>()
    factoryOf(::ObserveBillCommentsUseCase).bind<ObserveBillComments>()
    factoryOf(::AddBillCommentUseCase).bind<AddBillComment>()
    factoryOf(::EditBillCommentUseCase).bind<EditBillComment>()
    factoryOf(::DeleteBillCommentUseCase).bind<DeleteBillComment>()
    factoryOf(::LikeBillCommentUseCase).bind<LikeBillComment>()
    factoryOf(::LocateBillUseCase).bind<LocateBill>()
    singleOf(::RoomBillAttachmentLocalDataSource).bind<BillAttachmentLocalDataSource>()
    singleOf(::SupabaseBillAttachmentRemoteDataSource).bind<BillAttachmentRemoteDataSource>()
    singleOf(::BillAttachmentMapperImpl).bind<BillAttachmentMapper>()
    singleOf(::BillAttachmentRepositoryImpl).bind<BillAttachmentRepository>()
    factoryOf(::ObserveBillAttachmentsUseCase).bind<ObserveBillAttachments>()
    factoryOf(::AttachBillImageUseCase).bind<AttachBillImage>()
    factoryOf(::RemoveBillAttachmentUseCase).bind<RemoveBillAttachment>()
    factoryOf(::LoadBillAttachmentUrlsUseCase).bind<LoadBillAttachmentUrls>()
    factoryOf(::LoadBillAttachmentImageUseCase).bind<LoadBillAttachmentImage>()
    singleOf(::SupabaseBillShareLinkRemoteDataSource).bind<BillShareLinkRemoteDataSource>()
    singleOf(::SharedBillMapperImpl).bind<SharedBillMapper>()
    singleOf(::BillShareLinkRepositoryImpl).bind<BillShareLinkRepository>()
    factoryOf(::LoadBillShareLinkUseCase).bind<LoadBillShareLink>()
    factoryOf(::SetBillShareLinkUseCase).bind<SetBillShareLink>()
    factoryOf(::DisableBillShareLinkUseCase).bind<DisableBillShareLink>()
    factoryOf(::LoadSharedBillUseCase).bind<LoadSharedBill>()
    factoryOf(::CommentOnSharedBillUseCase).bind<CommentOnSharedBill>()
    factoryOf(::EditSharedBillCommentUseCase).bind<EditSharedBillComment>()
    factoryOf(::DeleteSharedBillCommentUseCase).bind<DeleteSharedBillComment>()
    factoryOf(::LikeSharedBillCommentUseCase).bind<LikeSharedBillComment>()
    singleOf(::SupabaseReceiptRemoteDataSource).bind<ReceiptRemoteDataSource>()
    singleOf(::ReceiptMapperImpl).bind<ReceiptMapper>()
    singleOf(::ReceiptRepositoryImpl).bind<ReceiptRepository>()
    factoryOf(::ReadReceiptUseCase).bind<ReadReceipt>()
}
