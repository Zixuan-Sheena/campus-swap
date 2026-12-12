package click.sheena.campusswap.ui.screens

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.widget.Toolbar
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import click.sheena.campusswap.R
import click.sheena.campusswap.data.ItemRepository
import click.sheena.campusswap.data.UserRepository
import click.sheena.campusswap.data.UserSession
import click.sheena.campusswap.ui.adapters.ItemHorizontalAdapter
import kotlinx.coroutines.launch

class UserItemsFragment : Fragment(R.layout.fragment_user_items) {
    companion object {
        const val ARG_USER_ID = "userId"
    }

    private var itemAdapter: ItemHorizontalAdapter? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val userId = arguments?.getString(ARG_USER_ID)
        val user = userId?.let { UserRepository.getUserById(it) }
        if (user == null) {
            findNavController().navigateUp()
            return
        }
        view.findViewById<Toolbar>(R.id.userItemsToolbar).setNavigationOnClickListener {
            findNavController().navigateUp()
        }
        view.findViewById<TextView>(R.id.userItemsName).text = user.name
        view.findViewById<View>(R.id.userStartChat).apply {
            isVisible = UserSession.getCurrentUser()?.id?.let { it != user.id } == true
            setOnClickListener {
                findNavController().navigate(
                    R.id.proposalEditFragment,
                    Bundle().apply { putString(ProposalEditFragment.ARG_OTHER_USER_ID, user.id) }
                )
            }
        }
        val adapter = ItemHorizontalAdapter(emptyList()) { item ->
            findNavController().navigate(
                R.id.itemDetailFragment,
                Bundle().apply { putString(ItemDetailFragment.ARG_ITEM_ID, item.id) }
            )
        }
        itemAdapter = adapter
        view.findViewById<RecyclerView>(R.id.userItemsRecyclerView).apply {
            layoutManager = LinearLayoutManager(requireContext())
            this.adapter = adapter
        }
    }

    override fun onResume() {
        super.onResume()
        val root = view ?: return
        val userId = arguments?.getString(ARG_USER_ID) ?: return
        viewLifecycleOwner.lifecycleScope.launch {
            val items = ItemRepository.getItemByOwnerId(userId).filter { it.isAvailable() }
            itemAdapter?.updateItems(items)
            root.findViewById<View>(R.id.userItemsEmpty).isVisible = items.isEmpty()
            root.findViewById<View>(R.id.userStartChat).isVisible =
                UserSession.getCurrentUser()?.id?.let { it != userId } == true
        }
    }

    override fun onDestroyView() {
        view?.findViewById<RecyclerView>(R.id.userItemsRecyclerView)?.adapter = null
        itemAdapter = null
        super.onDestroyView()
    }
}
