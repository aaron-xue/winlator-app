package com.winlator

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.fragment.app.Fragment
import androidx.preference.PreferenceManager
import com.winlator.container.Container
import com.winlator.container.ContainerManager
import com.winlator.contentdialog.ContentDialog
import com.winlator.contentdialog.StorageInfoDialog
import com.winlator.core.PreloaderDialog
import com.winlator.ui.ContainersScreen
import com.winlator.ui.theme.WinlatorTheme
import com.winlator.xenvironment.RootFS

class ContainersFragment : Fragment() {
    private lateinit var manager: ContainerManager
    private lateinit var preloaderDialog: PreloaderDialog
    private var containers by mutableStateOf<List<Container>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setHasOptionsMenu(true)
        preloaderDialog = PreloaderDialog(requireActivity())
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        manager = ContainerManager(requireContext())
        reloadContainers()
        (requireActivity() as AppCompatActivity).supportActionBar?.title = getString(R.string.containers)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val context = requireContext()
        val preferences = PreferenceManager.getDefaultSharedPreferences(context)
        val darkTheme = preferences.getInt("app_theme", SettingsFragment.APP_THEME_DARK.toInt()) != SettingsFragment.APP_THEME_LIGHT.toInt()

        return ComposeView(context).apply {
            setContent {
                WinlatorTheme(darkTheme = darkTheme) {
                    ContainersScreen(
                        containers = containers,
                        onRun = ::runContainer,
                        onOpenFileManager = { (activity as MainActivity).showFragment(ContainerFileManagerFragment(it.id)) },
                        onEdit = { (activity as MainActivity).showFragment(ContainerDetailFragment(it.id)) },
                        onDuplicate = ::duplicateContainer,
                        onRemove = ::removeContainer,
                        onInfo = { StorageInfoDialog(requireActivity(), it).show() },
                    )
                }
            }
        }
    }

    private fun reloadContainers() {
        containers = manager.containers.toList()
    }

    private fun runContainer(container: Container) {
        val intent = Intent(requireActivity(), XServerDisplayActivity::class.java)
        intent.putExtra("container_id", container.id)
        requireActivity().startActivity(intent)
    }

    private fun duplicateContainer(container: Container) {
        ContentDialog.confirm(requireContext(), R.string.do_you_want_to_duplicate_this_container) {
            preloaderDialog.show(R.string.duplicating_container)
            manager.duplicateContainerAsync(container) {
                preloaderDialog.close()
                reloadContainers()
            }
        }
    }

    private fun removeContainer(container: Container) {
        ContentDialog.confirm(requireContext(), R.string.do_you_want_to_remove_this_container) {
            preloaderDialog.show(R.string.removing_container)
            manager.removeContainerAsync(container) {
                preloaderDialog.close()
                reloadContainers()
            }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        inflater.inflate(R.menu.containers_menu, menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.menu_item_add) {
            if (!RootFS.find(requireContext()).isValid) return false
            parentFragmentManager.beginTransaction()
                .addToBackStack(null)
                .replace(R.id.FLFragmentContainer, ContainerDetailFragment())
                .commit()
            return true
        }
        return super.onOptionsItemSelected(item)
    }
}