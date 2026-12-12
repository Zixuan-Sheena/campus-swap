package click.sheena.campusswap.ui.screens

import android.os.Bundle
import android.view.View
import android.widget.GridLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.widget.Toolbar
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import click.sheena.campusswap.R
import click.sheena.campusswap.data.ConversationRepository
import click.sheena.campusswap.data.ExchangeRepository
import click.sheena.campusswap.data.ProposalRepository
import click.sheena.campusswap.data.UserRepository
import click.sheena.campusswap.data.UserSession
import click.sheena.campusswap.model.ExchangeStatus
import click.sheena.campusswap.ui.ProposalImage
import click.sheena.campusswap.ui.displayImagePath
import click.sheena.campusswap.ui.showProposalImages
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

class ExchangeDetailFragment : Fragment(R.layout.fragment_proposal) {
    companion object {
        const val ARG_EXCHANGE_ID = "exchangeId"
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<Toolbar>(R.id.proposalToolbar).apply {
            setTitle(R.string.exchange_title)
            setNavigationOnClickListener { findNavController().navigateUp() }
        }
    }

    override fun onResume() {
        super.onResume()
        viewLifecycleOwner.lifecycleScope.launch { showExchange() }
    }

    private suspend fun showExchange() {
        val root = view ?: return
        val userId = UserSession.getCurrentUser()?.id
        val id = arguments?.getString(ARG_EXCHANGE_ID)
        val exchange = id?.let { ExchangeRepository.getById(it) }
        val conversation = exchange?.let { ConversationRepository.getConversationById(it.conversationId) }
        val otherId = if (conversation != null && userId != null) ConversationRepository.getOtherUserId(conversation, userId) else null
        val proposal = exchange?.let { ProposalRepository.getById(it.proposalId) }
        if (exchange == null || conversation == null || userId == null || otherId == null || proposal == null ||
            proposal.conversationId != conversation.id) {
            findNavController().navigateUp()
            return
        }
        val otherName = UserRepository.getUserById(otherId)?.name ?: getString(R.string.unknown_user)
        root.findViewById<TextView>(R.id.proposalOtherLabel).text = getString(R.string.proposal_other_gives, otherName)
        val items = ProposalRepository.getCurrentItems(proposal.id)
        fun showItems(gridId: Int, ownerId: String) {
            root.findViewById<GridLayout>(gridId).showProposalImages(
                items.filter { it.ownerId == ownerId }.map { ProposalImage(it.id, it.title, it.displayImagePath(), it.status) }
            ) { itemId ->
                findNavController().navigate(R.id.itemDetailFragment,
                    Bundle().apply { putString(ItemDetailFragment.ARG_ITEM_ID, itemId) })
            }
        }
        showItems(R.id.proposalOtherItems, otherId)
        showItems(R.id.proposalYourItems, userId)
        val date = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(proposal.meetingAt))
        root.findViewById<TextView>(R.id.proposalMeeting).text = getString(R.string.proposal_meeting, date)
        root.findViewById<TextView>(R.id.proposalLocation).text = getString(R.string.proposal_location, proposal.eircode)
        root.findViewById<TextView>(R.id.proposalStatus).setText(when (exchange.status) {
            ExchangeStatus.AWAITING_HANDOVER -> R.string.exchange_awaiting
            ExchangeStatus.COMPLETED -> R.string.exchange_completed
            ExchangeStatus.CANCELLED -> R.string.exchange_cancelled
        })
        val confirmed = if (userId == conversation.userLowId) exchange.lowConfirmedAt != null else exchange.highConfirmedAt != null
        val awaiting = exchange.status == ExchangeStatus.AWAITING_HANDOVER
        root.findViewById<View>(R.id.proposalActions).isVisible = awaiting
        root.findViewById<View>(R.id.proposalEdit).isVisible = false
        root.findViewById<MaterialButton>(R.id.proposalAccept).apply {
            setText(if (confirmed) R.string.exchange_confirmed else R.string.exchange_confirm)
            isEnabled = !confirmed
            setOnClickListener {
                isEnabled = false
                viewLifecycleOwner.lifecycleScope.launch {
                    if (!ExchangeRepository.confirm(exchange.id, userId)) {
                        Toast.makeText(requireContext(), R.string.exchange_action_failed, Toast.LENGTH_SHORT).show()
                    }
                    showExchange()
                }
            }
        }
        root.findViewById<MaterialButton>(R.id.proposalClose).apply {
            setText(R.string.exchange_cancel)
            isEnabled = exchange.lowConfirmedAt == null && exchange.highConfirmedAt == null
            setOnClickListener {
                isEnabled = false
                viewLifecycleOwner.lifecycleScope.launch {
                    if (!ExchangeRepository.cancel(exchange.id, userId)) {
                        Toast.makeText(requireContext(), R.string.exchange_action_failed, Toast.LENGTH_SHORT).show()
                    }
                    showExchange()
                }
            }
        }
    }
}
