package com.splitsmart.ui.expense

import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.tabs.TabLayout
import com.splitsmart.R
import com.splitsmart.data.model.*
import com.splitsmart.data.repository.ExpenseRepository
import com.splitsmart.databinding.FragmentExpenseBinding
import com.splitsmart.utils.Utils
import java.text.SimpleDateFormat
import java.util.*
import com.splitsmart.data.model.Currency

class ExpenseFragment : Fragment() {

    private var _binding: FragmentExpenseBinding? = null
    private val binding get() = _binding!!
    private lateinit var repo: ExpenseRepository
    private lateinit var expenseAdapter: ExpenseListAdapter
    private lateinit var balanceAdapter: BalanceSummaryAdapter

    // Filter state
    private var activeCategory: ExpenseCategory? = null
    private var activeTab = 0  // 0=Expenses, 1=Balances, 2=Summary

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentExpenseBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        repo = ExpenseRepository(requireContext())
        repo.seedDefaultMembers()

        setupTabs()
        setupRecyclerViews()
        setupClickListeners()
        refreshAll()
    }

    override fun onResume() {
        super.onResume()
        refreshAll()
    }

    private fun setupTabs() {
        binding.tabLayout.addTab(binding.tabLayout.newTab().setText("Expenses"))
        binding.tabLayout.addTab(binding.tabLayout.newTab().setText("Balances"))
        binding.tabLayout.addTab(binding.tabLayout.newTab().setText("Summary"))

        binding.tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                activeTab = tab.position
                updateTabView()
            }
            override fun onTabUnselected(tab: TabLayout.Tab?) {}
            override fun onTabReselected(tab: TabLayout.Tab?) {}
        })
    }

    private fun setupRecyclerViews() {
        expenseAdapter = ExpenseListAdapter(
            onEdit   = { expense -> openAddEditSheet(expense) },
            onDelete = { expense ->
                showDeleteConfirm(expense) { repo.deleteExpense(expense.id); refreshAll() }
            }
        )
        binding.rvExpenses.layoutManager = LinearLayoutManager(requireContext())
        binding.rvExpenses.adapter = expenseAdapter

        balanceAdapter = BalanceSummaryAdapter { balance ->
            openSettleSheet(balance)
        }
        binding.rvBalances.layoutManager = LinearLayoutManager(requireContext())
        binding.rvBalances.adapter = balanceAdapter
    }

    private fun setupClickListeners() {
        binding.fabAddExpense.setOnClickListener { openAddEditSheet(null) }
        binding.btnManageMembers.setOnClickListener { openMembersSheet() }
        binding.btnFilterCategory.setOnClickListener { openCategoryFilter() }
        binding.btnClearFilter.setOnClickListener {
            activeCategory = null
            binding.btnClearFilter.visibility = View.GONE
            binding.btnFilterCategory.text = "📂 Category"
            refreshAll()
        }
    }

    // ── REFRESH ───────────────────────────────────────────────

    private fun refreshAll() {
        val allExpenses = repo.getAllExpenses()
        val filtered = if (activeCategory != null)
            allExpenses.filter { it.category == activeCategory }
        else allExpenses

        // Header stats
        val totalSpend = repo.getTotalGroupSpend()
        val balances   = repo.getBalanceEntries()
        val members    = repo.getAllMembers()

        binding.tvTotalSpend.text  = "₹${"%.2f".format(totalSpend)}"
        binding.tvExpenseCount.text = "${allExpenses.filter { !it.isSettlement }.size} expenses"
        binding.tvMemberCount.text  = "${members.size} members"
        binding.tvUnsettled.text    = "${balances.size} unsettled"

        updateTabView()
        expenseAdapter.submitList(filtered)
        balanceAdapter.submitList(balances)
        updateSummaryTab()
    }

    private fun updateTabView() {
        when (activeTab) {
            0 -> {
                binding.rvExpenses.visibility = View.VISIBLE
                binding.rvBalances.visibility = View.GONE
                binding.summaryContainer.visibility = View.GONE
                binding.emptyState.visibility =
                    if (repo.getAllExpenses().isEmpty()) View.VISIBLE else View.GONE
            }
            1 -> {
                binding.rvExpenses.visibility = View.GONE
                binding.rvBalances.visibility = View.VISIBLE
                binding.summaryContainer.visibility = View.GONE
                val balances = repo.getBalanceEntries()
                binding.emptyState.visibility =
                    if (balances.isEmpty()) View.VISIBLE else View.GONE
                binding.tvEmptyStateMsg.text = "✅ All settled up!"
                balanceAdapter.submitList(balances)
            }
            2 -> {
                binding.rvExpenses.visibility = View.GONE
                binding.rvBalances.visibility = View.GONE
                binding.summaryContainer.visibility = View.VISIBLE
                binding.emptyState.visibility = View.GONE
                updateSummaryTab()
            }
        }
    }

    private fun updateSummaryTab() {
        val memberBalances = repo.getMemberNetBalances()
        val members        = repo.getAllMembers()
        val categorySpend  = repo.getExpensesByCategory()

        // Member balances
        val sb = StringBuilder()
        members.forEach { m ->
            val net = memberBalances[m.id] ?: 0.0
            val arrow = when {
                net > 0.01  -> "🟢 gets back ₹${"%.2f".format(net)}"
                net < -0.01 -> "🔴 owes ₹${"%.2f".format(-net)}"
                else        -> "✅ settled"
            }
            sb.appendLine("${m.avatarEmoji} ${m.name}  —  $arrow")
        }
        binding.tvMemberSummary.text = sb.toString().trimEnd()

        // Category breakdown
        val cSb = StringBuilder()
        categorySpend.entries
            .sortedByDescending { it.value }
            .forEach { (cat, amt) ->
                cSb.appendLine("${cat.emoji} ${cat.label}  —  ₹${"%.2f".format(amt)}")
            }
        binding.tvCategorySummary.text = cSb.toString().ifBlank { "No expenses yet" }.trimEnd()
    }

    // ── ADD / EDIT EXPENSE SHEET ──────────────────────────────

    fun openAddEditSheet(existing: Expense?) {
        val dialog    = BottomSheetDialog(requireContext(), R.style.BottomSheetTheme)
        val shBinding = com.splitsmart.databinding.SheetAddExpenseBinding.inflate(layoutInflater)
        dialog.setContentView(shBinding.root)

        val members   = repo.getAllMembers().filter { it.isActive }
        val isEdit    = existing != null

        shBinding.tvSheetTitle.text = if (isEdit) "Edit Expense" else "Add Expense"

        // Pre-fill fields
        if (isEdit) {
            shBinding.etDescription.setText(existing!!.description)
            shBinding.etAmount.setText("%.2f".format(existing.totalAmount))
            shBinding.etNotes.setText(existing.notes)
            shBinding.etTags.setText(existing.tags.joinToString(", "))
        }

        // Category spinner
        val categories = ExpenseCategory.values()
        val catAdapter = ArrayAdapter(requireContext(),
            android.R.layout.simple_spinner_item,
            categories.map { "${it.emoji} ${it.label}" })
        catAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        shBinding.spinnerCategory.adapter = catAdapter
        if (isEdit) shBinding.spinnerCategory.setSelection(categories.indexOf(existing!!.category))

        // Currency spinner
        val currencies = Currency.values()
        val currAdapter = ArrayAdapter(requireContext(),
            android.R.layout.simple_spinner_item,
            currencies.map { "${it.symbol} ${it.code}" })
        currAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        shBinding.spinnerCurrency.adapter = currAdapter
        if (isEdit) shBinding.spinnerCurrency.setSelection(currencies.indexOf(existing!!.currency))

        // Paid by spinner
        val memberAdapter = ArrayAdapter(requireContext(),
            android.R.layout.simple_spinner_item,
            members.map { "${it.avatarEmoji} ${it.name}" })
        memberAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        shBinding.spinnerPaidBy.adapter = memberAdapter
        if (isEdit) {
            val paidByIdx = members.indexOfFirst { it.id == existing!!.paidById }
            if (paidByIdx >= 0) shBinding.spinnerPaidBy.setSelection(paidByIdx)
        }

        // Split type
        val splitTypes = SplitType.values()
        val splitAdapter = ArrayAdapter(requireContext(),
            android.R.layout.simple_spinner_item,
            splitTypes.map { it.label })
        splitAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        shBinding.spinnerSplitType.adapter = splitAdapter
        if (isEdit) shBinding.spinnerSplitType.setSelection(splitTypes.indexOf(existing!!.splitType))

        // Participants checkboxes + custom values
        val participantContainer = shBinding.participantContainer
        val selectedMembers = mutableSetOf<String>()
        val memberValues    = mutableMapOf<String, Double>()

        // Pre-select participants from existing
        if (isEdit) {
            existing!!.splits.forEach {
                selectedMembers.add(it.memberId)
                memberValues[it.memberId] = it.value
            }
        } else {
            members.forEach { selectedMembers.add(it.id) }
        }

        fun buildParticipantRows() {
            participantContainer.removeAllViews()
            val splitType = splitTypes[shBinding.spinnerSplitType.selectedItemPosition]
            val showInput = splitType != SplitType.EQUAL

            members.forEach { member ->
                val row = layoutInflater.inflate(R.layout.item_participant_row, participantContainer, false)
                val cb  = row.findViewById<CheckBox>(R.id.cbMember)
                val etV = row.findViewById<EditText>(R.id.etMemberValue)
                val tvH = row.findViewById<TextView>(R.id.tvMemberValueHint)

                cb.text       = "${member.avatarEmoji} ${member.name}"
                cb.isChecked  = member.id in selectedMembers

                if (showInput) {
                    etV.visibility = View.VISIBLE
                    tvH.visibility = View.VISIBLE
                    tvH.text = when (splitType) {
                        SplitType.UNEQUAL    -> "₹"
                        SplitType.PERCENTAGE -> "%"
                        SplitType.SHARES     -> "shares"
                        else -> ""
                    }
                    etV.setText(if (memberValues[member.id] != null && memberValues[member.id]!! > 0)
                        "%.2f".format(memberValues[member.id]) else "")
                    etV.addTextChangedListener(object : android.text.TextWatcher {
                        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                            memberValues[member.id] = s.toString().toDoubleOrNull() ?: 0.0
                        }
                        override fun afterTextChanged(s: android.text.Editable?) {}
                    })
                } else {
                    etV.visibility = View.GONE
                    tvH.visibility = View.GONE
                }

                cb.setOnCheckedChangeListener { _, checked ->
                    if (checked) selectedMembers.add(member.id)
                    else selectedMembers.remove(member.id)
                }
                participantContainer.addView(row)
            }
        }

        buildParticipantRows()
        shBinding.spinnerSplitType.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) { buildParticipantRows() }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        // Save button
        shBinding.btnSaveExpense.setOnClickListener {
            val desc   = shBinding.etDescription.text.toString().trim()
            val amount = shBinding.etAmount.text.toString().toDoubleOrNull()
            val notes  = shBinding.etNotes.text.toString().trim()
            val tags   = shBinding.etTags.text.toString().split(",").map { it.trim() }.filter { it.isNotEmpty() }
            val cat    = categories[shBinding.spinnerCategory.selectedItemPosition]
            val curr   = currencies[shBinding.spinnerCurrency.selectedItemPosition]
            val paidBy = members[shBinding.spinnerPaidBy.selectedItemPosition]
            val splitType = splitTypes[shBinding.spinnerSplitType.selectedItemPosition]
            val selectedParticipants = members.filter { it.id in selectedMembers }

            if (desc.isEmpty())       { Utils.showToast(requireContext(), "Description dalo"); return@setOnClickListener }
            if (amount == null || amount <= 0) { Utils.showToast(requireContext(), "Valid amount dalo"); return@setOnClickListener }
            if (selectedParticipants.isEmpty()) { Utils.showToast(requireContext(), "Koi participant select karo"); return@setOnClickListener }

            val rawSplits = selectedParticipants.map { m ->
                SplitShare(m.id, m.name, value = memberValues[m.id] ?: 0.0)
            }

            // Validate split inputs
            val splitError = SplitCalculator.validate(amount, splitType, rawSplits)
            if (splitError != null) { Utils.showToast(requireContext(), splitError); return@setOnClickListener }

            // Calculate actual owed amounts
            val calculatedSplits = SplitCalculator.calculate(amount, paidBy.id, splitType, rawSplits)

            val expense = (if (isEdit) existing!!.copy(
                description  = desc,
                totalAmount  = amount,
                currency     = curr,
                category     = cat,
                paidById     = paidBy.id,
                paidByName   = paidBy.name,
                splitType    = splitType,
                splits       = calculatedSplits,
                notes        = notes,
                tags         = tags
            ) else Expense(
                description  = desc,
                totalAmount  = amount,
                currency     = curr,
                category     = cat,
                paidById     = paidBy.id,
                paidByName   = paidBy.name,
                splitType    = splitType,
                splits       = calculatedSplits,
                notes        = notes,
                tags         = tags
            ))

            val result = if (isEdit) repo.updateExpense(expense) else repo.addExpense(expense)
            result.fold(
                onSuccess = {
                    Utils.vibrate(requireContext())
                    dialog.dismiss()
                    refreshAll()
                    Utils.showToast(requireContext(), if (isEdit) "Expense updated!" else "Expense added!")
                },
                onFailure = { Utils.showToast(requireContext(), it.message ?: "Error") }
            )
        }

        dialog.show()
    }

    // ── SETTLE SHEET ──────────────────────────────────────────

    private fun openSettleSheet(balance: BalanceEntry) {
        val dialog    = BottomSheetDialog(requireContext(), R.style.BottomSheetTheme)
        val shBinding = com.splitsmart.databinding.SheetSettleBinding.inflate(layoutInflater)
        dialog.setContentView(shBinding.root)

        shBinding.tvSettleTitle.text = "${balance.fromName} → ${balance.toName}"
        shBinding.etSettleAmount.setText("%.2f".format(balance.amount))
        shBinding.tvSettleHint.text  = "${balance.fromName} owes ${balance.toName} ₹${"%.2f".format(balance.amount)}"

        shBinding.btnConfirmSettle.setOnClickListener {
            val amt = shBinding.etSettleAmount.text.toString().toDoubleOrNull()
            if (amt == null || amt <= 0) { Utils.showToast(requireContext(), "Valid amount dalo"); return@setOnClickListener }
            val note = shBinding.etSettleNote.text.toString().trim()
            val settlement = Settlement(
                fromId   = balance.fromId,
                fromName = balance.fromName,
                toId     = balance.toId,
                toName   = balance.toName,
                amount   = amt,
                note     = note
            )
            repo.addSettlement(settlement)
            dialog.dismiss()
            refreshAll()
            Utils.showToast(requireContext(), "Settlement recorded! ✅")
        }
        dialog.show()
    }

    // ── MEMBERS SHEET ─────────────────────────────────────────

    private fun openMembersSheet() {
        val dialog    = BottomSheetDialog(requireContext(), R.style.BottomSheetTheme)
        val shBinding = com.splitsmart.databinding.SheetMembersBinding.inflate(layoutInflater)
        dialog.setContentView(shBinding.root)

        fun refreshMemberList() {
            val members = repo.getAllMembers()
            shBinding.llMemberList.removeAllViews()
            members.forEach { member ->
                val row = layoutInflater.inflate(R.layout.item_member_row, shBinding.llMemberList, false)
                row.findViewById<TextView>(R.id.tvMemberName).text = "${member.avatarEmoji} ${member.name}"
                row.findViewById<TextView>(R.id.tvMemberStatus).text = if (member.isActive) "Active" else "Inactive"
                row.findViewById<TextView>(R.id.tvMemberStatus).setTextColor(
                    if (member.isActive) 0xFF1BAB74.toInt() else 0xFFE63946.toInt()
                )
                row.findViewById<ImageButton>(R.id.btnRemoveMember).setOnClickListener {
                    repo.deactivateMember(member.id)
                    refreshMemberList()
                    refreshAll()
                }
                shBinding.llMemberList.addView(row)
            }
        }
        refreshMemberList()

        val emojis = listOf("😊","👦","👧","🧑","👩","🧔","👴","👵","🧒")
        var selectedEmoji = "😊"
        val emojiContainer = shBinding.emojiPicker
        emojis.forEach { emoji ->
            val tv = TextView(requireContext()).apply {
                text = emoji; textSize = 22f; setPadding(12, 8, 12, 8)
                setOnClickListener {
                    selectedEmoji = emoji
                    emojiContainer.children.forEach { (it as TextView).alpha = 0.5f }
                    alpha = 1f
                }
            }
            emojiContainer.addView(tv)
        }

        shBinding.btnAddMember.setOnClickListener {
            val name = shBinding.etNewMember.text.toString().trim()
            if (name.isEmpty()) { Utils.showToast(requireContext(), "Naam dalo"); return@setOnClickListener }
            val member = GroupMember(java.util.UUID.randomUUID().toString(), name, selectedEmoji)
            if (repo.addMember(member)) {
                shBinding.etNewMember.setText("")
                refreshMemberList()
                refreshAll()
                Utils.showToast(requireContext(), "$name added!")
            } else {
                Utils.showToast(requireContext(), "Member already exists")
            }
        }
        dialog.show()
    }

    // ── CATEGORY FILTER ───────────────────────────────────────

    private fun openCategoryFilter() {
        val categories = ExpenseCategory.values()
        val names = categories.map { "${it.emoji} ${it.label}" }.toTypedArray()
        android.app.AlertDialog.Builder(requireContext())
            .setTitle("Filter by Category")
            .setItems(names) { _, idx ->
                activeCategory = categories[idx]
                binding.btnFilterCategory.text = "${categories[idx].emoji} ${categories[idx].label}"
                binding.btnClearFilter.visibility = View.VISIBLE
                refreshAll()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ── DELETE CONFIRM ────────────────────────────────────────

    private fun showDeleteConfirm(expense: Expense, onConfirm: () -> Unit) {
        android.app.AlertDialog.Builder(requireContext())
            .setTitle("Delete Expense?")
            .setMessage("\"${expense.description}\" delete ho jayega. Balances recalculate ho jaayenge.")
            .setPositiveButton("Delete") { _, _ -> onConfirm() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

// Extension to iterate ViewGroup children
private val android.view.ViewGroup.children: Sequence<View>
    get() = sequence { for (i in 0 until childCount) yield(getChildAt(i)) }
