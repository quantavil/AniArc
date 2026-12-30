package com.quantavil.aniarc.feature.detail.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.core.designsystem.components.MediaRailSkeleton
import com.quantavil.aniarc.core.designsystem.components.SkeletonBox
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing

@Composable
internal fun DetailLoadingSkeleton(
    heroHeight: Dp,
    wide: Boolean,
    modifier: Modifier = Modifier,
) {
    if (wide) {
        Row(
            modifier = modifier.fillMaxSize(),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .width(376.dp)
                    .padding(bottom = 24.dp),
            ) {
                SkeletonBox(
                    shape = RectangleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(heroHeight),
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(horizontal = 20.dp),
                ) {
                    SkeletonBox(
                        shape = AniArcShapeTokens.Pill,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp),
                    )
                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        repeat(3) {
                            SkeletonBox(shape = CircleShape, modifier = Modifier.size(56.dp))
                        }
                    }
                }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 56.dp, start = 20.dp, end = 20.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(4) {
                        SkeletonBox(
                            shape = AniArcShapeTokens.Pill,
                            modifier = Modifier
                                .width(84.dp)
                                .height(38.dp),
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonBox(shape = AniArcShapeTokens.Chip, modifier = Modifier.fillMaxWidth().height(14.dp))
                    SkeletonBox(shape = AniArcShapeTokens.Chip, modifier = Modifier.fillMaxWidth(0.92f).height(14.dp))
                    SkeletonBox(shape = AniArcShapeTokens.Chip, modifier = Modifier.fillMaxWidth(0.75f).height(14.dp))
                }
                SkeletonBox(
                    shape = AniArcShapeTokens.PosterCard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp),
                )
            }
        }
    } else {
        Column(
            modifier = modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heroHeight),
            ) {
                SkeletonBox(
                    shape = RectangleShape,
                    modifier = Modifier.fillMaxSize(),
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                ) {
                    SkeletonBox(
                        shape = AniArcShapeTokens.Chip,
                        modifier = Modifier
                            .fillMaxWidth(0.72f)
                            .height(34.dp),
                    )
                    SkeletonBox(
                        shape = AniArcShapeTokens.Chip,
                        modifier = Modifier
                            .fillMaxWidth(0.52f)
                            .height(16.dp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SkeletonBox(
                            shape = AniArcShapeTokens.Pill,
                            modifier = Modifier
                                .width(82.dp)
                                .height(26.dp),
                        )
                        SkeletonBox(
                            shape = AniArcShapeTokens.Pill,
                            modifier = Modifier
                                .width(58.dp)
                                .height(26.dp),
                        )
                    }
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                SkeletonBox(
                    shape = AniArcShapeTokens.Pill,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp),
                )
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    repeat(3) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            SkeletonBox(shape = CircleShape, modifier = Modifier.size(56.dp))
                            SkeletonBox(
                                shape = AniArcShapeTokens.Chip,
                                modifier = Modifier
                                    .width(36.dp)
                                    .height(12.dp),
                            )
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            ) {
                repeat(4) {
                    SkeletonBox(
                        shape = AniArcShapeTokens.Pill,
                        modifier = Modifier
                            .width(80.dp)
                            .height(36.dp),
                    )
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                SkeletonBox(shape = AniArcShapeTokens.Chip, modifier = Modifier.fillMaxWidth().height(14.dp))
                SkeletonBox(shape = AniArcShapeTokens.Chip, modifier = Modifier.fillMaxWidth(0.92f).height(14.dp))
                SkeletonBox(shape = AniArcShapeTokens.Chip, modifier = Modifier.fillMaxWidth(0.68f).height(14.dp))
            }

            Spacer(modifier = Modifier.height(8.dp))
            MediaRailSkeleton(itemCount = 3)
        }
    }
}

@Composable
internal fun ReviewCardSkeleton(
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = AniArcShapeTokens.PosterCard,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SkeletonBox(shape = CircleShape, modifier = Modifier.size(40.dp))
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    SkeletonBox(shape = AniArcShapeTokens.Chip, modifier = Modifier.fillMaxWidth(0.42f).height(14.dp))
                    SkeletonBox(shape = AniArcShapeTokens.Chip, modifier = Modifier.fillMaxWidth(0.28f).height(11.dp))
                }
                SkeletonBox(shape = AniArcShapeTokens.Pill, modifier = Modifier.width(54.dp).height(24.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SkeletonBox(shape = AniArcShapeTokens.Chip, modifier = Modifier.width(88.dp).height(20.dp))
                SkeletonBox(shape = AniArcShapeTokens.Chip, modifier = Modifier.width(72.dp).height(20.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SkeletonBox(shape = AniArcShapeTokens.Chip, modifier = Modifier.fillMaxWidth().height(13.dp))
                SkeletonBox(shape = AniArcShapeTokens.Chip, modifier = Modifier.fillMaxWidth(0.94f).height(13.dp))
                SkeletonBox(shape = AniArcShapeTokens.Chip, modifier = Modifier.fillMaxWidth(0.76f).height(13.dp))
            }
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                SkeletonBox(shape = AniArcShapeTokens.Chip, modifier = Modifier.width(72.dp).height(18.dp))
                SkeletonBox(shape = AniArcShapeTokens.Chip, modifier = Modifier.width(84.dp).height(18.dp))
            }
        }
    }
}

@Composable
internal fun CharacterCardSkeleton(
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = AniArcShapeTokens.PosterCard,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
        ) {
            SkeletonBox(
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .width(60.dp)
                    .height(84.dp),
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                SkeletonBox(shape = AniArcShapeTokens.Chip, modifier = Modifier.fillMaxWidth(0.72f).height(15.dp))
                SkeletonBox(shape = AniArcShapeTokens.Chip, modifier = Modifier.width(56.dp).height(18.dp))
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(0.9f),
            ) {
                SkeletonBox(shape = AniArcShapeTokens.Chip, modifier = Modifier.fillMaxWidth(0.8f).height(13.dp))
                SkeletonBox(shape = AniArcShapeTokens.Chip, modifier = Modifier.width(28.dp).height(16.dp))
            }
            SkeletonBox(
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .width(60.dp)
                    .height(84.dp),
            )
        }
    }
}

@Composable
internal fun StatsMediaSkeleton(
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(AniArcSpacing.SectionVertical),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                SkeletonBox(shape = AniArcShapeTokens.Chip, modifier = Modifier.width(156.dp).height(22.dp))
                SkeletonBox(shape = AniArcShapeTokens.Chip, modifier = Modifier.width(72.dp).height(18.dp))
            }
            SkeletonBox(
                shape = AniArcShapeTokens.PosterCard,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(198.dp),
            )
            SkeletonBox(
                shape = AniArcShapeTokens.Pill,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SkeletonBox(shape = AniArcShapeTokens.Chip, modifier = Modifier.width(148.dp).height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SkeletonBox(
                    shape = AniArcShapeTokens.PosterCard,
                    modifier = Modifier
                        .width(240.dp)
                        .aspectRatio(16f / 9f),
                )
                SkeletonBox(
                    shape = AniArcShapeTokens.PosterCard,
                    modifier = Modifier
                        .width(120.dp)
                        .aspectRatio(16f / 9f),
                )
            }
        }
        SkeletonBox(
            shape = AniArcShapeTokens.PosterCard,
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp),
        )
    }
}
