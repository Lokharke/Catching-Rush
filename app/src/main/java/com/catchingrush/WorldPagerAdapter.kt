package com.catchingrush

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.catchingrush.characters.BoyCatchView
import com.catchingrush.characters.ChefCatchView
import com.catchingrush.characters.MonkeyCatchView

class WorldPagerAdapter(
    private val worlds: List<World>,
    private var rodType: RodShape
) : RecyclerView.Adapter<WorldPagerAdapter.WorldViewHolder>() {

    inner class WorldViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val boyCatch: BoyCatchView = view.findViewById(R.id.boyCatch)
        val monkeyCatch: MonkeyCatchView = view.findViewById(R.id.monkeyCatch)
        val chefCatch: ChefCatchView = view.findViewById(R.id.chefCatch)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): WorldViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_mascot_page, parent, false)
        return WorldViewHolder(view)
    }

    override fun onBindViewHolder(holder: WorldViewHolder, position: Int) {
        val world = worlds[position]

        // Hide all
        holder.boyCatch.visibility = View.GONE
        holder.monkeyCatch.visibility = View.GONE
        holder.chefCatch.visibility = View.GONE

        // Set rodType BEFORE making it visible so it renders correctly
        // Note: We use the dynamic 'shape' here based on the world,
        // ignoring the class-level 'rodType' to prevent bugs.
        val shape = WorldObjects.representativeShape(world)

        when (world) {
            World.ROD, World.MIXED -> {
                holder.boyCatch.rodType = shape
                holder.boyCatch.visibility = View.VISIBLE
            }
            World.MONKEY -> {
                holder.monkeyCatch.rodType = shape
                holder.monkeyCatch.visibility = View.VISIBLE
            }
            World.CHEF -> {
                holder.chefCatch.rodType = shape
                holder.chefCatch.visibility = View.VISIBLE
            }
        }
    }

    override fun getItemCount(): Int = worlds.size
}