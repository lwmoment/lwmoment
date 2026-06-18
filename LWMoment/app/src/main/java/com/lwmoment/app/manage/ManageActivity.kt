package com.lwmoment.app.manage

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.lwmoment.app.R
import com.lwmoment.app.databinding.ActivityManageBinding
import com.lwmoment.app.photo.DEFAULT_FILTERS
import com.lwmoment.app.photo.PhotoFrame
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class ManageActivity : AppCompatActivity() {

    private lateinit var binding: ActivityManageBinding
    private val PICK_FRAME_IMAGE = 101

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityManageBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBack.setOnClickListener { finish() }

        setupTabs()
        renderFilters()
        renderFrames()
    }

    private fun setupTabs() {
        binding.tabFilters.setOnClickListener {
            binding.tabFilters.setTextColor(getColor(R.color.purple_deep))
            binding.tabFrames.setTextColor(getColor(R.color.text_secondary))
            binding.filterSection.visibility = View.VISIBLE
            binding.frameSection.visibility = View.GONE
        }
        binding.tabFrames.setOnClickListener {
            binding.tabFrames.setTextColor(getColor(R.color.purple_deep))
            binding.tabFilters.setTextColor(getColor(R.color.text_secondary))
            binding.frameSection.visibility = View.VISIBLE
            binding.filterSection.visibility = View.GONE
        }
    }

    private fun renderFilters() {
        binding.filterList.layoutManager = LinearLayoutManager(this)
        binding.filterList.adapter = FilterManageAdapter(
            onToggle = { filterId, enabled ->
                if (enabled) FilterFrameManager.enableBuiltInFilter(this, filterId)
                else FilterFrameManager.disableBuiltInFilter(this, filterId)
                Toast.makeText(this,
                    if (enabled) "Filter diaktifkan" else "Filter dinonaktifkan",
                    Toast.LENGTH_SHORT).show()
            }
        )
    }

    private fun renderFrames() {
        val frames = FilterFrameManager.getFrames(this).filter { !it.isBuiltIn }

        binding.frameList.layoutManager = LinearLayoutManager(this)
        binding.frameList.adapter = FrameManageAdapter(frames,
            onDelete = { frame ->
                AlertDialog.Builder(this)
                    .setTitle("Hapus Frame")
                    .setMessage("Hapus frame '${frame.name}'?")
                    .setPositiveButton("Hapus") { _, _ ->
                        FilterFrameManager.deleteFrame(this, frame.id)
                        // Delete file too
                        if (frame.framePath.isNotEmpty()) File(frame.framePath).delete()
                        renderFrames()
                        Toast.makeText(this, "Frame dihapus", Toast.LENGTH_SHORT).show()
                    }
                    .setNegativeButton("Batal", null)
                    .show()
            }
        )

        binding.btnAddFrame.setOnClickListener {
            val intent = Intent(Intent.ACTION_GET_CONTENT).apply { type = "image/*" }
            startActivityForResult(intent, PICK_FRAME_IMAGE)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == PICK_FRAME_IMAGE && resultCode == Activity.RESULT_OK) {
            val uri = data?.data ?: return
            showNameDialog(uri)
        }
    }

    private fun showNameDialog(uri: Uri) {
        val input = EditText(this).apply {
            hint = "Nama frame..."
            setPadding(48, 32, 48, 32)
        }
        AlertDialog.Builder(this)
            .setTitle("Nama Frame Baru")
            .setView(input)
            .setPositiveButton("Simpan") { _, _ ->
                val name = input.text.toString().trim().ifEmpty { "Frame Baru" }
                saveFrameFromUri(uri, name)
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun saveFrameFromUri(uri: Uri, name: String) {
        try {
            val dir = File(filesDir, "frames")
            dir.mkdirs()
            val id = UUID.randomUUID().toString()
            val file = File(dir, "$id.png")

            contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(file).use { output -> input.copyTo(output) }
            }

            val frame = PhotoFrame(
                id = id,
                name = name,
                framePath = file.absolutePath,
                thumbnailPath = file.absolutePath,
                isBuiltIn = false
            )
            FilterFrameManager.addCustomFrame(this, frame)
            renderFrames()
            Toast.makeText(this, "Frame '$name' ditambahkan!", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Gagal menyimpan frame", Toast.LENGTH_SHORT).show()
        }
    }
}

// ── Filter Manage Adapter ──
class FilterManageAdapter(
    private val onToggle: (String, Boolean) -> Unit
) : RecyclerView.Adapter<FilterManageAdapter.VH>() {

    private val filters = DEFAULT_FILTERS

    inner class VH(view: View) : RecyclerView.ViewHolder(view) {
        val name: TextView = view.findViewById(R.id.filterName)
        val toggle: Switch = view.findViewById(R.id.filterToggle)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_manage_filter, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val filter = filters[position]
        val ctx = holder.itemView.context
        holder.name.text = filter.name
        holder.toggle.isChecked = FilterFrameManager.isFilterEnabled(ctx, filter.id)
        holder.toggle.setOnCheckedChangeListener { _, checked ->
            onToggle(filter.id, checked)
        }
    }

    override fun getItemCount() = filters.size
}

// ── Frame Manage Adapter ──
class FrameManageAdapter(
    private val frames: List<PhotoFrame>,
    private val onDelete: (PhotoFrame) -> Unit
) : RecyclerView.Adapter<FrameManageAdapter.VH>() {

    inner class VH(view: View) : RecyclerView.ViewHolder(view) {
        val thumb: ImageView = view.findViewById(R.id.frameThumbManage)
        val name: TextView = view.findViewById(R.id.frameName)
        val btnDelete: ImageButton = view.findViewById(R.id.btnDeleteFrame)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_manage_frame, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val frame = frames[position]
        holder.name.text = frame.name
        if (frame.thumbnailPath.isNotEmpty()) {
            holder.thumb.setImageURI(Uri.fromFile(File(frame.thumbnailPath)))
        }
        holder.btnDelete.setOnClickListener { onDelete(frame) }
    }

    override fun getItemCount() = frames.size
}
