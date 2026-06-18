package com.lwmoment.app.ui

import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.ColorMatrixColorFilter
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.lwmoment.app.R
import com.lwmoment.app.databinding.ActivityFilterBinding
import com.lwmoment.app.manage.FilterFrameManager
import com.lwmoment.app.photo.PhotoFilter
import com.lwmoment.app.photo.PhotoProcessor

class FilterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityFilterBinding
    private var selectedFilter: PhotoFilter? = null
    private lateinit var adapter: FilterAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFilterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val session = SessionHolder.session ?: run { finish(); return }
        val firstPhoto = session.photos.firstOrNull()?.let {
            BitmapFactory.decodeByteArray(it, 0, it.size)
        }

        // Load filters from manager (bawaan + custom)
        val filters = FilterFrameManager.getFilters(this)
        selectedFilter = filters.firstOrNull() // default: original

        adapter = FilterAdapter(filters, firstPhoto) { filter ->
            selectedFilter = filter
            // Update preview
            firstPhoto?.let { bmp ->
                val filtered = PhotoProcessor.applyFilter(bmp, filter)
                binding.previewImage.setImageBitmap(filtered)
            }
        }

        binding.filterList.layoutManager =
            LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        binding.filterList.adapter = adapter

        // Set initial preview
        firstPhoto?.let { binding.previewImage.setImageBitmap(it) }

        binding.btnNext.setOnClickListener {
            SessionHolder.session?.selectedFilter = selectedFilter
            startActivity(Intent(this, FrameActivity::class.java))
            finish()
        }

        binding.btnSkip.setOnClickListener {
            SessionHolder.session?.selectedFilter = null
            startActivity(Intent(this, FrameActivity::class.java))
            finish()
        }
    }
}

class FilterAdapter(
    private val filters: List<PhotoFilter>,
    private val sampleBitmap: android.graphics.Bitmap?,
    private val onSelected: (PhotoFilter) -> Unit
) : RecyclerView.Adapter<FilterAdapter.VH>() {

    private var selectedPos = 0

    inner class VH(view: View) : RecyclerView.ViewHolder(view) {
        val image: ImageView = view.findViewById(R.id.filterThumb)
        val label: TextView = view.findViewById(R.id.filterLabel)
        val selectedRing: View = view.findViewById(R.id.selectedRing)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_filter, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val filter = filters[position]
        holder.label.text = filter.name

        sampleBitmap?.let { bmp ->
            val filtered = PhotoProcessor.applyFilter(bmp, filter)
            holder.image.setImageBitmap(filtered)
        }

        holder.selectedRing.visibility = if (position == selectedPos) View.VISIBLE else View.GONE

        holder.itemView.setOnClickListener {
            val prev = selectedPos
            selectedPos = position
            notifyItemChanged(prev)
            notifyItemChanged(position)
            onSelected(filter)
        }
    }

    override fun getItemCount() = filters.size
}
