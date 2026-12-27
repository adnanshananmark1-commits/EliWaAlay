package com.eliwaalay.app.ui

import android.app.Dialog
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.view.Window
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.eliwaalay.app.R
import com.eliwaalay.app.data.Currency
import com.eliwaalay.app.data.DataStore
import com.eliwaalay.app.data.FinancialRank
import com.eliwaalay.app.data.MoneyFormatter
import com.eliwaalay.app.data.RankSystem
import com.google.android.material.button.MaterialButton
import java.util.Locale

object RankDialogs {

    fun isDarkMode(context: Context): Boolean {
        val uiMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return uiMode == Configuration.UI_MODE_NIGHT_YES
    }

    fun isArabic(context: Context): Boolean {
        val locales = androidx.appcompat.app.AppCompatDelegate.getApplicationLocales()
        val lang = if (!locales.isEmpty) locales.get(0)?.language else Locale.getDefault().language
        return (lang ?: "ar").startsWith("ar")
    }

    /** Shows all 10 financial ranks with the user's current rank highlighted at the top. */
    fun showAllRanks(context: Context) {
        val store = DataStore(context)
        val (currentRank, monthlyUsd) = RankSystem.getCurrentRank(store)
        val isAr = isArabic(context)
        val isDark = isDarkMode(context)
        val dp = context.resources.displayMetrics.density

        val dialog = Dialog(context)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_card)
            setPadding((18 * dp).toInt(), (18 * dp).toInt(), (18 * dp).toInt(), (14 * dp).toInt())
        }

        // Title
        root.addView(TextView(context).apply {
            text = context.getString(R.string.ranks_title)
            setTextColor(ContextCompat.getColor(context, R.color.text_primary))
            textSize = 19f
            setTypeface(typeface, Typeface.BOLD)
        })

        root.addView(TextView(context).apply {
            text = context.getString(
                R.string.ranks_income_note,
                MoneyFormatter.formatWhole(monthlyUsd, Currency.USD)
            )
            setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
            textSize = 12f
            setPadding(0, (3 * dp).toInt(), 0, (12 * dp).toInt())
        })

        // Current rank hero card
        val heroCard = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 16f * dp
                setColor(if (isDark) currentRank.bgDarkHex else currentRank.bgLightHex)
                setStroke((1.5f * dp).toInt(), currentRank.accentHex)
            }
            setPadding((14 * dp).toInt(), (14 * dp).toInt(), (14 * dp).toInt(), (14 * dp).toInt())
        }
        heroCard.addView(ImageView(context).apply {
            setImageResource(currentRank.badgeRes)
            layoutParams = LinearLayout.LayoutParams((58 * dp).toInt(), (58 * dp).toInt())
        })
        val heroText = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = (12 * dp).toInt()
            }
        }
        heroText.addView(TextView(context).apply {
            text = "${currentRank.emoji} ${currentRank.title(isAr)}"
            setTextColor(ContextCompat.getColor(context, R.color.text_primary))
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
        })
        heroText.addView(TextView(context).apply {
            text = "«${currentRank.desc(isAr)}»"
            setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
            textSize = 12.5f
            setPadding(0, (2 * dp).toInt(), 0, (2 * dp).toInt())
        })
        heroText.addView(TextView(context).apply {
            text = "${currentRank.category(isAr)} • ${currentRank.range(isAr)}"
            setTextColor(if (isDark) 0xFFF5F4FA.toInt() else currentRank.accentHex)
            textSize = 11.5f
            setTypeface(typeface, Typeface.BOLD)
        })
        heroCard.addView(heroText)
        root.addView(heroCard)

        // Scrollable list of all 10 ranks
        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (context.resources.displayMetrics.heightPixels * 0.48).toInt()
            ).apply {
                topMargin = (12 * dp).toInt()
            }
        }
        val list = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        RankSystem.ALL_RANKS.forEach { rank ->
            val isCurrent = rank.level == currentRank.level
            val isUnlocked = rank.level <= currentRank.level
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                alpha = if (isUnlocked) 1f else 0.55f
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 13f * dp
                    setColor(
                        if (isCurrent) (if (isDark) rank.bgDarkHex else rank.bgLightHex)
                        else ContextCompat.getColor(context, R.color.surface_subtle)
                    )
                    if (isCurrent) setStroke((1.5f * dp).toInt(), rank.accentHex)
                }
                setPadding((10 * dp).toInt(), (10 * dp).toInt(), (10 * dp).toInt(), (10 * dp).toInt())
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = (8 * dp).toInt()
                }
            }

            row.addView(ImageView(context).apply {
                setImageResource(rank.badgeRes)
                layoutParams = LinearLayout.LayoutParams((40 * dp).toInt(), (40 * dp).toInt())
            })

            val col = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = (10 * dp).toInt()
                }
            }
            col.addView(TextView(context).apply {
                text = "${rank.level}. ${rank.emoji} ${rank.title(isAr)}"
                setTextColor(ContextCompat.getColor(context, R.color.text_primary))
                textSize = 13.5f
                setTypeface(typeface, Typeface.BOLD)
            })
            col.addView(TextView(context).apply {
                text = rank.desc(isAr)
                setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
                textSize = 11.5f
            })
            col.addView(TextView(context).apply {
                text = "${rank.category(isAr)} • ${rank.range(isAr)}"
                setTextColor(if (isDark) 0xFFD4D4E0.toInt() else rank.accentHex)
                textSize = 11f
                setTypeface(typeface, Typeface.BOLD)
            })
            row.addView(col)

            if (isCurrent) {
                row.addView(TextView(context).apply {
                    text = context.getString(R.string.ranks_current_badge)
                    setTextColor(Color.WHITE)
                    textSize = 10f
                    setTypeface(typeface, Typeface.BOLD)
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = 8f * dp
                        setColor(rank.accentHex)
                    }
                    setPadding((7 * dp).toInt(), (3 * dp).toInt(), (7 * dp).toInt(), (3 * dp).toInt())
                })
            }

            list.addView(row)
        }
        scroll.addView(list)
        root.addView(scroll)

        root.addView(MaterialButton(context).apply {
            text = context.getString(R.string.close)
            setTextColor(ContextCompat.getColor(context, R.color.on_primary))
            setBackgroundColor(ContextCompat.getColor(context, R.color.primary))
            cornerRadius = (12 * dp).toInt()
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (44 * dp).toInt()
            ).apply {
                topMargin = (10 * dp).toInt()
            }
            setOnClickListener { dialog.dismiss() }
        })

        dialog.setContentView(root)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.window?.setLayout(
            (context.resources.displayMetrics.widthPixels * 0.94).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        dialog.show()
    }

    /** Gentle animated celebration dialog when the user promotes to a higher rank. */
    fun showRankUpCelebration(context: Context, newRank: FinancialRank) {
        val isAr = isArabic(context)
        val isDark = isDarkMode(context)
        val dp = context.resources.displayMetrics.density

        val dialog = Dialog(context)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 22f * dp
                setColor(ContextCompat.getColor(context, R.color.surface_card))
                setStroke((2 * dp).toInt(), newRank.accentHex)
            }
            setPadding((24 * dp).toInt(), (24 * dp).toInt(), (24 * dp).toInt(), (18 * dp).toInt())
        }

        root.addView(TextView(context).apply {
            text = context.getString(R.string.ranks_promoted_label)
            setTextColor(if (isDark) 0xFFE5E7EB.toInt() else newRank.accentHex)
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
        })

        val badgeImg = ImageView(context).apply {
            setImageResource(newRank.badgeRes)
            layoutParams = LinearLayout.LayoutParams((96 * dp).toInt(), (96 * dp).toInt()).apply {
                topMargin = (14 * dp).toInt()
                bottomMargin = (10 * dp).toInt()
            }
            scaleX = 0.2f
            scaleY = 0.2f
            alpha = 0f
        }
        root.addView(badgeImg)

        root.addView(TextView(context).apply {
            text = "${newRank.emoji} ${newRank.title(isAr)}"
            setTextColor(ContextCompat.getColor(context, R.color.text_primary))
            textSize = 22f
            gravity = Gravity.CENTER
            setTypeface(typeface, Typeface.BOLD)
        })

        root.addView(TextView(context).apply {
            text = "«${newRank.desc(isAr)}»"
            setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, (6 * dp).toInt(), 0, (4 * dp).toInt())
        })

        root.addView(TextView(context).apply {
            text = "${newRank.category(isAr)} • ${newRank.range(isAr)}"
            setTextColor(if (isDark) 0xFFE5E7EB.toInt() else newRank.accentHex)
            textSize = 12.5f
            setTypeface(typeface, Typeface.BOLD)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 10f * dp
                setColor(if (isDark) newRank.bgDarkHex else newRank.bgLightHex)
            }
            setPadding((12 * dp).toInt(), (5 * dp).toInt(), (12 * dp).toInt(), (5 * dp).toInt())
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = (8 * dp).toInt()
            }
        })

        root.addView(MaterialButton(context).apply {
            text = context.getString(R.string.ranks_promoted_btn)
            setTextColor(Color.WHITE)
            setBackgroundColor(newRank.accentHex)
            cornerRadius = (12 * dp).toInt()
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (46 * dp).toInt()
            ).apply {
                topMargin = (18 * dp).toInt()
            }
            setOnClickListener { dialog.dismiss() }
        })

        dialog.setContentView(root)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.window?.setLayout(
            (context.resources.displayMetrics.widthPixels * 0.88).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        dialog.show()

        // Smooth playful spring-like entrance for the new badge
        badgeImg.animate()
            .scaleX(1.12f)
            .scaleY(1.12f)
            .alpha(1f)
            .setDuration(260)
            .withEndAction {
                badgeImg.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(160)
                    .start()
            }
            .start()
    }
}
