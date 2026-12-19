package com.daftari.app.ui.misc

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.daftari.app.databinding.FragmentPlaceholderBinding
import com.daftari.app.ui.design.Depth

class PlaceholderFragment : Fragment() {
    companion object {
        fun new(t: String, d: String) = PlaceholderFragment().apply {
            arguments = Bundle().apply { putString("t", t); putString("d", d) }
        }
    }
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val b = FragmentPlaceholderBinding.inflate(i, c, false)
        // طبقة العمق (١٧ ديسمبر ٢٠٢٦): إطار محفور + كروت بتدرّج وحدّ ذهبي.
        Depth.attachFrame(b.root)
        Depth.deepenCards(b.root)
        b.tvPhTitle.text = arguments?.getString("t") ?: ""
        b.tvPhDesc.text = arguments?.getString("d") ?: ""
        return b.root
    }
}
