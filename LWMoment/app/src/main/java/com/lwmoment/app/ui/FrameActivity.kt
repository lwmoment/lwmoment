package com.lwmoment.app.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.lwmoment.app.R
import com.lwmoment.app.databinding.ActivityFrameBinding
import com.lwmoment.app.manage.FilterFrameManager
import com.lwmoment.app.photo.PhotoFrame

class FrameActivity : AppCompatActivity() {

    private lateinit var binding: ActivityFrameBinding
    private var selectedFrame: PhotoFrame? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFrameBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val frames = FilterFrameManager.getFrames(this)

        val adapter = FrameAdapter(frames) { frame ->
            selectedFrame = frame
        }

        binding.frameList.layoutManager = GridLayoutManager(this, 3)
        binding.frameList.adapter = adapter

        binding.btnUseFrame.setOnClickListener {
            SessionHolder.session?.selectedFrame = selectedFrame
            goToResult()
        }

        binding.btnNoFrame.setOnClickListener {
            SessionHolder.session?.selectedFrame = null
            goToResult()
        }
    }

    private fun goToResult() {
        startActivity(Intent(this, ResultActivity::class.java))
        finish()
    }
}

class FrameAdapter(
    private val frames: List<PhotoFrame>,
    private val onSelected: (PhotoFrame) -> Unit
) : RecyclerView.Adapter<FrameAdapter.VH>() {

    private var selectedPos = -1

    inner class VH(view: View) : RecyclerView.ViewHolder(view) {
        val image: ImageView = view.findViewById(R.id.frameThumb)
        val label: TextView = view.findViewById(R.id.frameLabel)
        val selectedRing: View = view.findViewById(R.id.selectedRing)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_frame, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val frame = frames[position]
        holder.label.text = frame.name

        if (frame.thumbnailPath.isNotEmpty()) {
            Glide.with(holder.itemView).load(frame.thumbnailPath).into(holder.image)
        } else if (frame.builtInRes != 0) {
            holder.image.setImageResource(frame.builtInRes)
        }

        holder.selectedRing.visibility = if (position == selectedPos) View.VISIBLE else View.GONE

        holder.itemView.setOnClickListener {
            val prev = selectedPos
            selectedPos = position
            notifyItemChanged(prev)
            notifyItemChanged(position)
            onSelected(frame)
        }
    }

    override fun getItemCount() = frames.size
}
